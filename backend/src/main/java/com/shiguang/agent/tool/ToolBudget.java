package com.shiguang.agent.tool;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 单轮对话的工具调用预算。
 *
 * <p>模型偶尔会连续调用多个工具，次数过多既慢也容易绕开提示词。
 * 每次请求新建一个预算对象放进工具上下文，超过上限后工具返回固定说明，
 * 让模型直接收尾。</p>
 */
public class ToolBudget {

    private final int max;
    private final AtomicInteger used = new AtomicInteger();

    public ToolBudget(int max) {
        this.max = Math.max(1, max);
    }

    /** 申请一次调用；返回 false 表示本轮已用完。 */
    public boolean tryAcquire() {
        return used.incrementAndGet() <= max;
    }

    public int getUsed() {
        return used.get();
    }

    public int getMax() {
        return max;
    }
}
