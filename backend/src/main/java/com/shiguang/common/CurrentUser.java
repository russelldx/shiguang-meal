package com.shiguang.common;

import cn.dev33.satoken.stp.StpUtil;

/**
 * 当前登录用户的快捷入口，避免各处重复取 token。
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static long id() {
        return StpUtil.getLoginIdAsLong();
    }
}
