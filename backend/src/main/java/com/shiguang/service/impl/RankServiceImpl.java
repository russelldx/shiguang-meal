package com.shiguang.service.impl;

import com.shiguang.cache.RedisKeys;
import com.shiguang.domain.dto.StatsDtos;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.domain.entity.User;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.mapper.UserMapper;
import com.shiguang.service.RankService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 本周记录榜：Redis ZSET 维护，按自然周分键。
 *
 * <p>一致性策略：记录写入时增量加一；删除与每日凌晨用数据库重建兜底。
 * 重建加分布式锁，多实例同时触发也只执行一次。Redis 不可用时直接查数据库，
 * 排行榜是装饰性数据，不能因为它挂掉影响主流程。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RankServiceImpl implements RankService {

    private final StringRedisTemplate redis;
    private final MealRecordMapper mealMapper;
    private final UserMapper userMapper;

    @Override
    public void onMealCreated(MealRecord record) {
        try {
            String key = RedisKeys.WEEK_RANK.key(record.getEatenAt().toLocalDate());
            if (!key.equals(currentKey())) {
                return;
            }
            redis.opsForZSet().incrementScore(key, String.valueOf(record.getUserId()), 1);
            redis.expire(key, RedisKeys.WEEK_RANK.ttl());
        } catch (Exception e) {
            log.warn("排行榜增量更新失败，等待定时重建: {}", e.getMessage());
        }
    }

    @Override
    public void onMealDeleted(MealRecord record) {
        // 删除一条记录后精确扣减会受跨周影响，直接重建当前周更可靠。
        rebuildCurrentWeek();
    }

    @Override
    public List<RankItem> top(int limit, long currentUserId) {
        List<RankItem> items = readFromRedis(limit, currentUserId);
        if (items.isEmpty()) {
            items = readFromDatabase(limit, currentUserId);
        }
        return items;
    }

    @Override
    @Scheduled(cron = "0 5 3 * * ?")
    public void scheduledRebuild() {
        rebuildCurrentWeek();
    }

    /** 重建当前周榜单，带 Redis 分布式锁，避免多实例重复计算。 */
    @Override
    public void rebuildCurrentWeek() {
        Boolean locked = null;
        try {
            locked = redis.opsForValue()
                    .setIfAbsent(RedisKeys.RANK_LOCK.key(), "1", RedisKeys.RANK_LOCK.ttl());
            if (!Boolean.TRUE.equals(locked)) {
                return;
            }
            LocalDate monday = LocalDate.now().with(WeekFields.ISO.dayOfWeek(), 1);
            String key = RedisKeys.WEEK_RANK.key(monday);
            List<StatsDtos.RankUserRow> rows = mealMapper.selectWeekRank(
                    monday.atStartOfDay(), monday.plusDays(7).atStartOfDay(), 100);
            redis.delete(key);
            for (StatsDtos.RankUserRow row : rows) {
                redis.opsForZSet().add(key, String.valueOf(row.getUserId()), row.getMealCount());
            }
            redis.expire(key, RedisKeys.WEEK_RANK.ttl());
        } catch (Exception e) {
            log.warn("排行榜重建失败: {}", e.getMessage());
        } finally {
            if (Boolean.TRUE.equals(locked)) {
                try {
                    redis.delete(RedisKeys.RANK_LOCK.key());
                } catch (Exception ignored) {
                    // 锁到期自动释放，忽略删除失败
                }
            }
        }
    }

    private List<RankItem> readFromRedis(int limit, long currentUserId) {
        try {
            Set<ZSetOperations.TypedTuple<String>> tuples = redis.opsForZSet()
                    .reverseRangeWithScores(currentKey(), 0, limit - 1);
            if (tuples == null || tuples.isEmpty()) {
                return List.of();
            }
            List<Long> userIds = tuples.stream()
                    .map(t -> Long.valueOf(t.getValue()))
                    .toList();
            var names = userMapper.selectBatchIds(userIds).stream()
                    .collect(Collectors.toMap(User::getId, User::getNickname));
            List<RankItem> items = new ArrayList<>();
            int rank = 1;
            for (ZSetOperations.TypedTuple<String> tuple : tuples) {
                long userId = Long.parseLong(tuple.getValue());
                items.add(new RankItem(rank++, names.getOrDefault(userId, "饭友"),
                        tuple.getScore() == null ? 0 : tuple.getScore().intValue(),
                        userId == currentUserId));
            }
            return items;
        } catch (Exception e) {
            log.warn("读取排行榜失败，回退数据库: {}", e.getMessage());
            return List.of();
        }
    }

    private List<RankItem> readFromDatabase(int limit, long currentUserId) {
        LocalDate monday = LocalDate.now().with(WeekFields.ISO.dayOfWeek(), 1);
        List<StatsDtos.RankUserRow> rows = mealMapper.selectWeekRank(
                monday.atStartOfDay(), monday.plusDays(7).atStartOfDay(), limit);
        if (rows.isEmpty()) {
            return List.of();
        }
        var names = userMapper.selectBatchIds(rows.stream().map(StatsDtos.RankUserRow::getUserId).toList())
                .stream().collect(Collectors.toMap(User::getId, User::getNickname));
        List<RankItem> items = new ArrayList<>();
        int rank = 1;
        for (StatsDtos.RankUserRow row : rows) {
            items.add(new RankItem(rank++, names.getOrDefault(row.getUserId(), "饭友"),
                    row.getMealCount(), row.getUserId() == currentUserId));
        }
        return items;
    }

    private String currentKey() {
        return RedisKeys.WEEK_RANK.key(LocalDate.now());
    }
}
