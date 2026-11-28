package com.shiguang.agent.limit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记需要按用户做每分钟限流的方法。
 *
 * <p>被标记方法的第一个参数必须是用户 id（long 或 Long），
 * 额度取自 {@code app.ai.rate-limit-per-minute}。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AiRateLimit {
}
