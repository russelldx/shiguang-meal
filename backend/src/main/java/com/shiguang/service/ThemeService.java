package com.shiguang.service;

import com.shiguang.domain.dto.ThemeDtos;
import com.shiguang.domain.entity.UserTheme;
import org.springframework.web.multipart.MultipartFile;

/**
 * 主题：预设 + 主色/辅色 + 样式 + 背景图。前端把颜色写进 CSS 变量。
 */
public interface ThemeService {

    ThemeDtos.ThemeVo get();

    ThemeDtos.ThemeVo update(ThemeDtos.ThemeReq req);

    String uploadBackground(MultipartFile file);

    UserTheme load(long userId);
}
