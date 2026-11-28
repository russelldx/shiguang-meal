package com.shiguang.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 主题与外观设置。颜色使用十六进制字符串，前端直接写入 CSS 变量。
 */
public final class ThemeDtos {

    private ThemeDtos() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ThemeReq {

        @NotBlank(message = "请选择预设主题")
        @Size(max = 24)
        private String preset;

        @NotBlank(message = "请选择样式")
        @Pattern(regexp = "soft|minimal|bold", message = "样式只能是 soft/minimal/bold")
        private String style;

        @NotBlank(message = "请选择主色")
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "主色格式应为 #RRGGBB")
        private String primaryColor;

        @NotBlank(message = "请选择辅色")
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "辅色格式应为 #RRGGBB")
        private String accentColor;

        @Size(max = 255)
        private String backgroundUrl;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ThemeVo {

        private String preset;
        private String style;
        private String primaryColor;
        private String accentColor;
        private String backgroundUrl;
    }
}
