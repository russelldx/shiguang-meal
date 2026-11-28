package com.shiguang.service;

import com.shiguang.domain.entity.MealRecord;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 本周记录榜：Redis ZSET 维护，按自然周分键。
 */
public interface RankService {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    class RankItem {

        private int rank;
        private String nickname;
        private int count;
        private boolean me;
    }

    void onMealCreated(MealRecord record);

    void onMealDeleted(MealRecord record);

    List<RankItem> top(int limit, long currentUserId);

    void scheduledRebuild();

    void rebuildCurrentWeek();
}
