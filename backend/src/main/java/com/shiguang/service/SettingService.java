package com.shiguang.service;

import com.shiguang.domain.dto.SettingDtos;
import com.shiguang.domain.entity.UserSetting;

/**
 * 用户设置：本周花费是否展示、周预算、天气城市、聊天上下文限额与 AI 写权限。
 */
public interface SettingService {

    SettingDtos.SettingVo get();

    SettingDtos.SettingVo update(SettingDtos.SettingReq req);

    UserSetting load(long userId);
}
