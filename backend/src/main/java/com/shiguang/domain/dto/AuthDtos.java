package com.shiguang.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 认证相关入参与出参。
 */
public final class AuthDtos {

    private AuthDtos() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginReq {

        @NotBlank(message = "请输入用户名")
        @Size(max = 32, message = "用户名过长")
        private String username;

        @NotBlank(message = "请输入密码")
        @Size(max = 64, message = "密码过长")
        private String password;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegisterReq {

        @NotBlank(message = "请输入用户名")
        @Pattern(regexp = "^[a-zA-Z0-9_]{3,32}$", message = "用户名为 3-32 位字母、数字或下划线")
        private String username;

        @NotBlank(message = "请输入密码")
        @Size(min = 6, max = 32, message = "密码长度 6-32 位")
        private String password;

        @Size(max = 16, message = "昵称过长")
        private String nickname;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserVo {

        private Long id;
        private String username;
        private String nickname;
        private String avatarUrl;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuthVo {

        private String token;
        private UserVo user;
    }
}
