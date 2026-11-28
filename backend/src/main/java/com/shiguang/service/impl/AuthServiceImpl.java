package com.shiguang.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.common.BizException;
import com.shiguang.common.ErrorCode;
import com.shiguang.config.AppProperties;
import com.shiguang.domain.entity.User;
import com.shiguang.domain.entity.UserSetting;
import com.shiguang.domain.entity.UserTheme;
import com.shiguang.domain.dto.AuthDtos;
import com.shiguang.mapper.UserMapper;
import com.shiguang.mapper.UserSettingMapper;
import com.shiguang.mapper.UserThemeMapper;
import com.shiguang.service.AuthService;
import com.shiguang.service.ChatContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 账号密码认证：BCrypt 存密码，sa-token 发放令牌（Redis 存储会话）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final UserThemeMapper themeMapper;
    private final UserSettingMapper settingMapper;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final ChatContextService contextService;

    @Override
    @Transactional
    public AuthDtos.AuthVo register(AuthDtos.RegisterReq req) {
        long exists = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, req.getUsername()));
        if (exists > 0) {
            throw new BizException("用户名已被占用");
        }
        User user = new User();
        user.setUsername(req.getUsername());
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setNickname(req.getNickname() == null || req.getNickname().isBlank()
                ? req.getUsername() : req.getNickname().trim());
        userMapper.insert(user);
        initProfile(user.getId());
        StpUtil.login(user.getId());
        return new AuthDtos.AuthVo(StpUtil.getTokenValue(), toVo(user));
    }

    @Override
    public AuthDtos.AuthVo login(AuthDtos.LoginReq req) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, req.getUsername()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码不正确");
        }
        StpUtil.login(user.getId());
        return new AuthDtos.AuthVo(StpUtil.getTokenValue(), toVo(user));
    }

    @Override
    public AuthDtos.UserVo me() {
        User user = userMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        return toVo(user);
    }

    @Override
    public User current() {
        User user = userMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        return user;
    }

    /** 注册或首次登录时补齐主题与设置，避免后续到处判空。 */
    @Override
    @Transactional
    public void initProfile(long userId) {
        if (themeMapper.selectById(userId) == null) {
            UserTheme theme = new UserTheme();
            theme.setUserId(userId);
            theme.setPreset("warm");
            theme.setStyle("soft");
            theme.setPrimaryColor("#A9542F");
            theme.setAccentColor("#B8894B");
            themeMapper.insert(theme);
        }
        if (settingMapper.selectById(userId) == null) {
            UserSetting setting = new UserSetting();
            setting.setUserId(userId);
            setting.setShowWeekSpending(1);
            setting.setWeeklyBudget(new BigDecimal("150.00"));
            setting.setProvince(properties.getWeather().getProvince());
            setting.setCity(properties.getWeather().getCity());
            setting.setChatContextLimit(contextService.normalizeLimit(null));
            setting.setAgentAllowAdd(1);
            setting.setAgentAllowUpdate(0);
            setting.setAgentAllowDelete(0);
            settingMapper.insert(setting);
        }
    }

    private AuthDtos.UserVo toVo(User user) {
        return new AuthDtos.UserVo(user.getId(), user.getUsername(), user.getNickname(), user.getAvatarUrl());
    }

    /** 启动时准备预置账号，首次打开就有内容可看。 */
    @Override
    @Transactional
    public void initDemoAccount() {
        AppProperties.Demo demo = properties.getDemo();
        User exist = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, demo.getUsername()));
        if (exist != null) {
            initProfile(exist.getId());
            return;
        }
        User user = new User();
        user.setUsername(demo.getUsername());
        user.setPasswordHash(passwordEncoder.encode(demo.getPassword()));
        user.setNickname(demo.getNickname());
        userMapper.insert(user);
        initProfile(user.getId());
        log.info("已创建预置账号 {}", demo.getUsername());
    }
}
