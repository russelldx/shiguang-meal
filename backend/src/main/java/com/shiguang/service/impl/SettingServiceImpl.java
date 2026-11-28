package com.shiguang.service.impl;

import com.shiguang.common.CurrentUser;
import com.shiguang.domain.dto.SettingDtos;
import com.shiguang.domain.entity.UserSetting;
import com.shiguang.mapper.UserSettingMapper;
import com.shiguang.service.AuthService;
import com.shiguang.service.ChatContextService;
import com.shiguang.service.SettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户设置：本周花费是否展示、周预算、天气城市、聊天上下文限额。
 */
@Service
@RequiredArgsConstructor
public class SettingServiceImpl implements SettingService {

    private final UserSettingMapper settingMapper;
    private final AuthService authService;
    private final ChatContextService contextService;

    @Override
    public SettingDtos.SettingVo get() {
        return toVo(load(CurrentUser.id()));
    }

    @Override
    @Transactional
    public SettingDtos.SettingVo update(SettingDtos.SettingReq req) {
        long userId = CurrentUser.id();
        UserSetting setting = load(userId);
        if (req.getShowWeekSpending() != null) {
            setting.setShowWeekSpending(req.getShowWeekSpending());
        }
        if (req.getWeeklyBudget() != null) {
            setting.setWeeklyBudget(req.getWeeklyBudget());
        }
        if (req.getProvince() != null && !req.getProvince().isBlank()) {
            setting.setProvince(req.getProvince());
        }
        if (req.getCity() != null && !req.getCity().isBlank()) {
            setting.setCity(req.getCity());
        }
        if (req.getChatContextLimit() != null) {
            setting.setChatContextLimit(contextService.normalizeLimit(req.getChatContextLimit()));
        }
        if (req.getAgentAllowAdd() != null) {
            setting.setAgentAllowAdd(req.getAgentAllowAdd());
        }
        if (req.getAgentAllowUpdate() != null) {
            setting.setAgentAllowUpdate(req.getAgentAllowUpdate());
        }
        if (req.getAgentAllowDelete() != null) {
            setting.setAgentAllowDelete(req.getAgentAllowDelete());
        }
        settingMapper.updateById(setting);
        return toVo(setting);
    }

    @Override
    public UserSetting load(long userId) {
        UserSetting setting = settingMapper.selectById(userId);
        if (setting == null) {
            authService.initProfile(userId);
            setting = settingMapper.selectById(userId);
        }
        return setting;
    }

    private SettingDtos.SettingVo toVo(UserSetting setting) {
        return new SettingDtos.SettingVo(setting.getShowWeekSpending(), setting.getWeeklyBudget(),
                setting.getProvince(), setting.getCity(),
                contextService.normalizeLimit(setting.getChatContextLimit()),
                normalizeFlag(setting.getAgentAllowAdd(), 1),
                normalizeFlag(setting.getAgentAllowUpdate(), 0),
                normalizeFlag(setting.getAgentAllowDelete(), 0));
    }

    private static int normalizeFlag(Integer value, int fallback) {
        return value == null ? fallback : (value == 1 ? 1 : 0);
    }
}
