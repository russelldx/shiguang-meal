package com.shiguang.service;

import com.shiguang.domain.dto.AuthDtos;
import com.shiguang.domain.entity.User;

/**
 * 账号密码认证：BCrypt 存密码，sa-token 发放令牌（Redis 存储会话）。
 */
public interface AuthService {

    /** 注册并直接登录，返回令牌与用户信息。 */
    AuthDtos.AuthVo register(AuthDtos.RegisterReq req);

    /** 账号密码登录。 */
    AuthDtos.AuthVo login(AuthDtos.LoginReq req);

    /** 当前登录用户的基础信息。 */
    AuthDtos.UserVo me();

    /** 当前登录用户实体，供主题、设置等服务补齐资料。 */
    User current();

    /** 注册或首次登录时补齐主题与设置，避免后续到处判空。 */
    void initProfile(long userId);

    /** 启动时准备预置账号，首次打开就有内容可看。 */
    void initDemoAccount();
}
