package com.shiguang.service.impl;

import com.shiguang.common.BizException;
import com.shiguang.common.CurrentUser;
import com.shiguang.domain.dto.ThemeDtos;
import com.shiguang.domain.entity.UserTheme;
import com.shiguang.mapper.UserThemeMapper;
import com.shiguang.service.AuthService;
import com.shiguang.service.FileStorage;
import com.shiguang.service.ThemeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 主题：预设 + 主色/辅色 + 样式 + 背景图。前端把颜色写进 CSS 变量。
 */
@Service
@RequiredArgsConstructor
public class ThemeServiceImpl implements ThemeService {

    private final UserThemeMapper themeMapper;
    private final FileStorage fileStorage;
    private final AuthService authService;

    @Override
    public ThemeDtos.ThemeVo get() {
        return toVo(load(CurrentUser.id()));
    }

    @Override
    @Transactional
    public ThemeDtos.ThemeVo update(ThemeDtos.ThemeReq req) {
        long userId = CurrentUser.id();
        UserTheme theme = load(userId);
        theme.setPreset(req.getPreset());
        theme.setStyle(req.getStyle());
        theme.setPrimaryColor(req.getPrimaryColor());
        theme.setAccentColor(req.getAccentColor());
        theme.setBackgroundUrl(req.getBackgroundUrl());
        themeMapper.updateById(theme);
        return toVo(theme);
    }

    @Override
    @Transactional
    public String uploadBackground(MultipartFile file) {
        long userId = CurrentUser.id();
        String url = fileStorage.storeImage(file, "background");
        UserTheme theme = load(userId);
        theme.setBackgroundUrl(url);
        themeMapper.updateById(theme);
        return url;
    }

    @Override
    public UserTheme load(long userId) {
        UserTheme theme = themeMapper.selectById(userId);
        if (theme == null) {
            authService.initProfile(userId);
            theme = themeMapper.selectById(userId);
        }
        if (theme == null) {
            throw BizException.notFound("主题不存在");
        }
        return theme;
    }

    private ThemeDtos.ThemeVo toVo(UserTheme theme) {
        return new ThemeDtos.ThemeVo(theme.getPreset(), theme.getStyle(), theme.getPrimaryColor(),
                theme.getAccentColor(), theme.getBackgroundUrl());
    }
}
