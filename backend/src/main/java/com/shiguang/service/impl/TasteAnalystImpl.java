package com.shiguang.service.impl;

import com.shiguang.domain.dto.RecommendDtos;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.service.TasteAnalyst;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 口味聚类：对近 90 天记录按“单价 × 频次”做轻量 K-Means（k=3），
 * 结果用人类语言命名，例如“日常口粮”“偶尔改善”。
 *
 * <p>选择确定性聚类而不是调外部模型：结果稳定、无需密钥、响应快，
 * 也方便向用户解释为什么这些菜被归到一组。</p>
 */
@Service
@RequiredArgsConstructor
public class TasteAnalystImpl implements TasteAnalyst {

    private static final int K = 3;
    private static final int MAX_ITER = 30;
    private static final int DAYS = 90;

    private final MealRecordMapper mealMapper;

    @Override
    public RecommendDtos.TasteProfileVo profile(long userId) {
        LocalDateTime start = LocalDateTime.now().minusDays(DAYS);
        List<MealRecord> records = mealMapper.selectRange(userId, start, LocalDateTime.now().plusDays(1));
        if (records.isEmpty()) {
            return new RecommendDtos.TasteProfileVo(
                    "还没有记录，先记几笔，我才能看出你的口味。", 0, List.of(), List.of());
        }

        Map<String, FoodStat> stats = aggregate(records);
        List<FoodStat> items = new ArrayList<>(stats.values());
        if (items.size() < K) {
            RecommendDtos.ClusterVo single = new RecommendDtos.ClusterVo(
                    "初始口味", "记录还不多，暂不聚类", records.size(),
                    items.stream().map(s -> s.name).toList(), mealHint(items));
            return new RecommendDtos.TasteProfileVo(
                    "近 " + DAYS + " 天记录了 " + records.size() + " 次，常吃 " + joinTop(items, 3) + "。",
                    records.size(), List.of(single), topNames(items, 3));
        }

        List<FoodStat> sorted = items.stream()
                .sorted(Comparator.comparingDouble((FoodStat s) -> s.avgPrice.doubleValue()))
                .toList();
        double[][] centroids = new double[K][2];
        for (int i = 0; i < K; i++) {
            FoodStat seed = sorted.get((int) ((sorted.size() - 1) * (i / (double) (K - 1))));
            centroids[i] = new double[]{seed.avgPrice.doubleValue(), seed.count};
        }

        int[] assignment = new int[sorted.size()];
        for (int iter = 0; iter < MAX_ITER; iter++) {
            boolean changed = false;
            for (int i = 0; i < sorted.size(); i++) {
                double[] point = {sorted.get(i).avgPrice.doubleValue(), sorted.get(i).count};
                int best = nearest(point, centroids);
                if (assignment[i] != best) {
                    assignment[i] = best;
                    changed = true;
                }
            }
            if (!changed && iter > 0) {
                break;
            }
            double[][] sums = new double[K][2];
            int[] counts = new int[K];
            for (int i = 0; i < sorted.size(); i++) {
                sums[assignment[i]][0] += sorted.get(i).avgPrice.doubleValue();
                sums[assignment[i]][1] += sorted.get(i).count;
                counts[assignment[i]]++;
            }
            for (int k = 0; k < K; k++) {
                if (counts[k] > 0) {
                    centroids[k][0] = sums[k][0] / counts[k];
                    centroids[k][1] = sums[k][1] / counts[k];
                }
            }
        }

        Map<Integer, List<FoodStat>> groups = new LinkedHashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            groups.computeIfAbsent(assignment[i], k -> new ArrayList<>()).add(sorted.get(i));
        }

        List<RecommendDtos.ClusterVo> clusters = new ArrayList<>();
        for (List<FoodStat> group : groups.values()) {
            double price = group.stream().mapToDouble(s -> s.avgPrice.doubleValue()).average().orElse(0);
            double freq = group.stream().mapToInt(s -> s.count).average().orElse(0);
            String label = labelOf(price, freq);
            clusters.add(new RecommendDtos.ClusterVo(label,
                    "均价 " + BigDecimal.valueOf(price).setScale(1, RoundingMode.HALF_UP) + " 元，"
                            + "平均吃 " + BigDecimal.valueOf(freq).setScale(1, RoundingMode.HALF_UP) + " 次",
                    group.stream().mapToInt(s -> s.count).sum(),
                    group.stream().map(s -> s.name).toList(),
                    mealHint(group)));
        }
        clusters.sort(Comparator.comparingInt(RecommendDtos.ClusterVo::getCount).reversed());

        String summary = "近 " + DAYS + " 天记录 " + records.size() + " 次，分成 "
                + clusters.size() + " 类："
                + String.join("、", clusters.stream().map(RecommendDtos.ClusterVo::getLabel).toList())
                + "。常吃 " + joinTop(items, 3) + "，可以试试换一档价位或口味。";
        return new RecommendDtos.TasteProfileVo(summary, records.size(), clusters, topNames(items, 3));
    }

    Map<String, FoodStat> aggregate(List<MealRecord> records) {
        Map<String, FoodStat> stats = new LinkedHashMap<>();
        for (MealRecord record : records) {
            String key = record.getFoodName();
            FoodStat stat = stats.computeIfAbsent(key, k -> new FoodStat());
            stat.name = key;
            stat.count++;
            stat.totalPrice = stat.totalPrice.add(record.getAmount() == null
                    ? BigDecimal.ZERO : record.getAmount());
            stat.mealTypes.add(record.getMealType());
            if (record.getEatenAt() != null) {
                long days = ChronoUnit.DAYS.between(record.getEatenAt().toLocalDate(),
                        java.time.LocalDate.now());
                stat.minDays = Math.min(stat.minDays, (int) Math.max(0, days));
            }
        }
        stats.values().forEach(s -> s.avgPrice = s.count == 0 ? BigDecimal.ZERO
                : s.totalPrice.divide(BigDecimal.valueOf(s.count), 2, RoundingMode.HALF_UP));
        return stats;
    }

    private int nearest(double[] point, double[][] centroids) {
        int best = 0;
        double bestDistance = Double.MAX_VALUE;
        for (int k = 0; k < centroids.length; k++) {
            double dp = (point[0] - centroids[k][0]) / 20.0;
            double df = (point[1] - centroids[k][1]) / 5.0;
            double distance = dp * dp + df * df;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = k;
            }
        }
        return best;
    }

    private String labelOf(double price, double freq) {
        if (price >= 20) {
            return "偶尔改善";
        }
        if (freq >= 3 && price <= 15) {
            return "日常口粮";
        }
        if (freq >= 2.5) {
            return "高频常吃";
        }
        if (freq <= 1) {
            return "偶尔尝鲜";
        }
        return "稳定中档";
    }

    private String mealHint(List<FoodStat> group) {
        Map<Integer, Integer> counter = new LinkedHashMap<>();
        for (FoodStat stat : group) {
            for (Integer type : stat.mealTypes) {
                counter.merge(type, 1, Integer::sum);
            }
        }
        int top = counter.entrySet().stream().max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(2);
        return switch (top) {
            case 1 -> "多在早餐出现";
            case 2 -> "午餐主力";
            case 3 -> "晚餐常客";
            case 4 -> "加餐/夜宵";
            default -> "三餐都有";
        };
    }

    private String joinTop(List<FoodStat> items, int n) {
        return String.join("、", topNames(items, n));
    }

    private List<String> topNames(List<FoodStat> items, int n) {
        return items.stream()
                .sorted(Comparator.comparingInt((FoodStat s) -> s.count).reversed())
                .limit(n)
                .map(s -> s.name)
                .toList();
    }

    static class FoodStat {
        String name;
        int count;
        BigDecimal totalPrice = BigDecimal.ZERO;
        BigDecimal avgPrice = BigDecimal.ZERO;
        int minDays = Integer.MAX_VALUE;
        List<Integer> mealTypes = new ArrayList<>();
    }
}
