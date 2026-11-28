package com.shiguang.service.impl;

import com.shiguang.agent.llm.AiClient;
import com.shiguang.common.CurrentUser;
import com.shiguang.common.DateRanges;
import com.shiguang.domain.dto.HomeDtos;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.domain.entity.UserSetting;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.service.FeedService;
import com.shiguang.service.HomeService;
import com.shiguang.service.RecommendService;
import com.shiguang.service.SettingService;
import com.shiguang.service.TasteAnalyst;
import com.shiguang.service.WeatherService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/**
 * 首页聚合：一次请求拿到问候、天气、本周花费、今日推荐、每日内容。
 * 聚合在服务端完成，减少小程序端的请求次数。
 */
@Service
@RequiredArgsConstructor
public class HomeServiceImpl implements HomeService {

    private final SettingService settingService;
    private final WeatherService weatherService;
    private final MealRecordMapper mealMapper;
    private final RecommendService recommendService;
    private final TasteAnalyst tasteAnalyst;
    private final FeedService feedService;
    private final AiClient aiClient;

    @Override
    public HomeDtos.HomeVo home(Integer requestedMealType) {
        long userId = CurrentUser.id();
        UserSetting setting = settingService.load(userId);
        LocalDateTime now = LocalDateTime.now();
        HomeDtos.WeatherVo weather = weatherService.weather(setting.getProvince(), setting.getCity());

        DateRanges.Range week = DateRanges.ofPreset("week");
        BigDecimal weekSpending = mealMapper.sumAmount(userId, week.getFrom(), week.getTo());
        long weekCount = mealMapper.countMeals(userId, week.getFrom(), week.getTo());
        DateRanges.Range todayRange = DateRanges.ofDates(LocalDate.now(), LocalDate.now());
        long todayCount = mealMapper.countMeals(userId, todayRange.getFrom(), todayRange.getTo());
        boolean show = setting.getShowWeekSpending() == null || setting.getShowWeekSpending() == 1;

        int mealType = requestedMealType != null && requestedMealType >= 1 && requestedMealType <= 4
                ? requestedMealType : recommendService.currentMealType();
        var todayPick = recommendService.random(mealType);
        var lunch = recommendService.recent(2);
        var dinner = recommendService.recent(3);
        List<HomeDtos.FeedVo> feeds = feedService.today();

        String tasteSummary = "";
        try {
            tasteSummary = tasteAnalyst.profile(userId).getSummary();
        } catch (Exception ignored) {
            // 首页不因画像失败而不可用
        }

        return new HomeDtos.HomeVo(
                HomeDtos.greetingOf(now.getHour()), LocalDate.now(),
                LocalDate.now().getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.CHINA),
                weather, show, weekSpending, setting.getWeeklyBudget(), weekCount, todayCount,
                mealType, todayPick, List.of(lunch, dinner), feeds, tasteSummary,
                aiClient.available());
    }

    /** 单条记录检查：保留给以后的“今天记了没”提醒使用。 */
    @Override
    public boolean hasMealToday(long userId) {
        DateRanges.Range today = DateRanges.ofDates(LocalDate.now(), LocalDate.now());
        List<MealRecord> records = mealMapper.selectRange(userId, today.getFrom(), today.getTo());
        return !records.isEmpty();
    }
}
