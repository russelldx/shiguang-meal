package com.shiguang.agent.tool;

/**
 * 工具上下文键：约定的键名集中在这里，避免各处写字符串。
 */
public final class ToolContextKeys {

    /** 当前用户 id，由请求入口放入。 */
    public static final String USER_ID = "userId";

    /** 用户本轮原话，写工具用它做动作判定。 */
    public static final String USER_MESSAGE = "userMessage";

    /** 本轮工具调用预算，见 {@link ToolBudget}。 */
    public static final String BUDGET = "budget";

    private ToolContextKeys() {
    }
}
