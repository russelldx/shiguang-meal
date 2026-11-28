package com.shiguang.agent.tool;

import org.springframework.ai.chat.model.ToolContext;

/**
 * 工具侧的统一守卫：读用户与用户原话，并执行本轮工具预算。
 *
 * <p>工具方法不抛异常给模型：上下文缺失、预算用完都返回一句可读说明，
 * 模型据此直接回答或换个说法，不会看到堆栈。</p>
 */
public final class ToolGuard {

    /** 预算用完时的固定说明。 */
    public static final String BUDGET_EXHAUSTED = "本轮工具调用次数已达上限，请直接用已经拿到的信息回答用户。";

    /** 缺少用户上下文时的固定说明。 */
    public static final String NO_USER = "缺少用户上下文，无法查询或写入。";

    private ToolGuard() {
    }

    public static Long userId(ToolContext context) {
        Object value = value(context, ToolContextKeys.USER_ID);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public static String userMessage(ToolContext context) {
        Object value = value(context, ToolContextKeys.USER_MESSAGE);
        return value == null ? "" : String.valueOf(value);
    }

    /** 申请一次工具调用；返回 null 表示可以继续，否则返回给模型的说明。 */
    public static String acquire(ToolContext context) {
        Object value = value(context, ToolContextKeys.BUDGET);
        if (!(value instanceof ToolBudget budget)) {
            return null;
        }
        return budget.tryAcquire() ? null : BUDGET_EXHAUSTED;
    }

    private static Object value(ToolContext context, String key) {
        if (context == null || context.getContext() == null) {
            return null;
        }
        return context.getContext().get(key);
    }
}
