package com.shiguang.bootstrap;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.config.AppProperties;
import com.shiguang.service.RankService;
import com.shiguang.domain.entity.Food;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.domain.entity.User;
import com.shiguang.mapper.FoodMapper;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.mapper.MerchantMapper;
import com.shiguang.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 演示数据：给 demo 账号补一周的三餐记录，让首页、统计、画像有内容可看。
 * 只在 demo 账号没有任何记录时执行，真实使用不受影响。
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private final UserMapper userMapper;
    private final FoodMapper foodMapper;
    private final MerchantMapper merchantMapper;
    private final MealRecordMapper mealMapper;
    private final RankService rankService;
    private final AppProperties properties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User demo = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, properties.getDemo().getUsername()));
        if (demo == null) {
            return;
        }
        long existing = mealMapper.selectCount(Wrappers.<MealRecord>lambdaQuery()
                .eq(MealRecord::getUserId, demo.getId()));
        if (existing > 0) {
            return;
        }
        // 只挑午餐、晚餐可用的系统菜品（data.sql 中的 id），早餐组合不参与。
        int[] lunchFoods = {2, 5, 6, 7, 8, 9, 3};
        int[] dinnerFoods = {4, 3, 2, 5, 8, 9, 7};
        int[] ratings = {5, 4, 4, 5, 3, 4, 5, 4, 3};
        String[] notes = {"分量足", "有点咸", "下次还来", "性价比高", "排队久了点", "", "汤好喝", "", "还行"};
        for (int d = 6; d >= 0; d--) {
            LocalDate day = LocalDate.now().minusDays(d);
            insert(demo.getId(), lunchFoods[d % lunchFoods.length], 2,
                    day.atTime(12, 10), ratings[d % ratings.length],
                    notes[d % notes.length], "demo-" + day + "-lunch");
            insert(demo.getId(), dinnerFoods[d % dinnerFoods.length], 3,
                    day.atTime(18, 20), ratings[(d + 2) % ratings.length],
                    notes[(d + 3) % notes.length], "demo-" + day + "-dinner");
        }
        rankService.rebuildCurrentWeek();
        log.info("已为演示账号补充一周吃饭记录");
    }

    private void insert(Long userId, long foodId, int mealType, LocalDateTime eatenAt,
                        int rating, String note, String token) {
        Food food = foodMapper.selectById(foodId);
        if (food == null) {
            return;
        }
        MealRecord record = new MealRecord();
        record.setUserId(userId);
        record.setMerchantId(food.getMerchantId());
        record.setMerchantName(merchantMapper.selectById(food.getMerchantId()).getName());
        record.setFoodId(food.getId());
        record.setFoodName(food.getName());
        record.setFoodKind(food.getKind());
        record.setMealType(mealType);
        record.setAmount(food.getBasePrice());
        record.setRating(rating);
        record.setNote(note.isBlank() ? null : note);
        record.setClientToken(token);
        record.setEatenAt(eatenAt);
        mealMapper.insert(record);
    }
}
