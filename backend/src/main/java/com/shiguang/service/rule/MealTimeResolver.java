package com.shiguang.service.rule;

import com.shiguang.domain.entity.MealRecord;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.service.RecommendService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 餐次推断：把“现在几点、今天吃过什么、用户怎么说”合起来判断这一餐。
 *
 * <p>纯时间阈值不足以代表真实生活：上午十点半前都还算早饭，下午没到
 * 十七点半就不该被判成晚饭。所以先看用户原话里有没有明确的餐次，再结合
 * 今天的记录和时间窗口给出结论，并把依据一起返回，便于聊天和推荐解释
 * “为什么按这一餐来挑”。</p>
 */
@Service
@RequiredArgsConstructor
public class MealTimeResolver {

    private final MealRecordMapper mealMapper;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Decision {

        private int mealType;
        private String reason;
    }

    /** 按当前用户今天的记录推断餐次。 */
    public Decision resolve(long userId, String message) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dayStart = now.toLocalDate().atStartOfDay();
        List<MealRecord> today = mealMapper.selectRange(userId, dayStart, dayStart.plusDays(1));
        Set<Integer> recorded = new HashSet<>();
        for (MealRecord record : today) {
            if (record.getMealType() != null) {
                recorded.add(record.getMealType());
            }
        }
        return decide(message, recorded, now);
    }

    public int current(long userId) {
        return resolve(userId, null).getMealType();
    }

    /**
     * 纯函数版本，便于单测：message 里的明确餐次优先，其次看时间与今日记录。
     *
     * @param recorded 今天已经记录过的餐次（1 早餐 / 2 午餐 / 3 晚餐 / 4 加餐）
     */
    public static Decision decide(String message, Set<Integer> recorded, LocalDateTime now) {
        Integer explicit = explicitType(message);
        if (explicit != null) {
            return new Decision(explicit, "你提到了" + name(explicit));
        }

        int minutes = now.getHour() * 60 + now.getMinute();
        boolean hadLunch = recorded.contains(2);

        if (minutes < 5 * 60) {
            return new Decision(4, "这个点算夜宵或加餐");
        }
        if (minutes < 10 * 60 + 30) {
            return new Decision(1, "十点半前按早饭安排");
        }
        if (minutes < 17 * 60 + 30) {
            if (hadLunch) {
                return new Decision(4, "午饭已经吃过，晚饭要到十七点半以后，先按加餐安排");
            }
            return new Decision(2, "还没到晚饭时间，先按午饭安排");
        }
        if (minutes < 21 * 60) {
            return new Decision(3, "过了十七点半，按晚饭安排");
        }
        return new Decision(4, "这个点算夜宵或加餐");
    }

    private static Integer explicitType(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String text = message.trim();
        if (containsAny(text, "夜宵", "宵夜", "加餐", "下午茶")) {
            return 4;
        }
        if (containsAny(text, "早餐", "早饭", "早上吃", "明早吃")) {
            return 1;
        }
        if (containsAny(text, "午餐", "午饭", "中饭", "中午吃")) {
            return 2;
        }
        if (containsAny(text, "晚餐", "晚饭", "晚上吃", "今晚吃")) {
            return 3;
        }
        return null;
    }

    private static boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static String name(int type) {
        return RecommendService.mealTypeName(type);
    }
}
