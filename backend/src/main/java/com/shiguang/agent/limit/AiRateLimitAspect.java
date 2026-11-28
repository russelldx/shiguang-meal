package com.shiguang.agent.limit;

import com.shiguang.agent.config.AiProperties;
import com.shiguang.cache.RedisKeys;
import com.shiguang.common.BizException;
import com.shiguang.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 大模型调用限流切面：按用户每分钟计数，多实例共享 Redis 额度。
 *
 * <p>限流是横切关注点，放在切面里让 {@code AiClient} 只关心怎么调模型。
 * Redis 异常时放行，不因为限流组件故障阻断主流程。</p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AiRateLimitAspect {

    private final StringRedisTemplate redis;
    private final AiProperties properties;

    @Around("@annotation(com.shiguang.agent.limit.AiRateLimit)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        Long userId = firstUserId(joinPoint.getArgs());
        if (userId != null) {
            check(userId);
        }
        return joinPoint.proceed();
    }

    private void check(long userId) {
        try {
            String key = RedisKeys.AI_RATE_LIMIT.key(userId, LocalDateTime.now());
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, RedisKeys.AI_RATE_LIMIT.ttl());
            }
            if (count != null && count > properties.getRateLimitPerMinute()) {
                throw new BizException(ErrorCode.TOO_MANY_REQUESTS, "问得有点快，歇一分钟再来");
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("AI 限流检查失败，放行本次请求: {}", e.getMessage());
        }
    }

    private Long firstUserId(Object[] args) {
        if (args == null || args.length == 0 || !(args[0] instanceof Number number)) {
            return null;
        }
        return number.longValue();
    }
}
