package com.shiguang.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.shiguang.cache.CacheKey;
import com.shiguang.cache.RedisKeyPrefix;
import com.shiguang.cache.RedisKeys;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Redis 缓存配置。
 *
 * <p>缓存键统一带 {@code sg:cache:} 前缀，便于与 sa-token 的会话键、排行榜的 ZSET
 * 共存于同一个库而不互相干扰。区域名与过期时间集中在
 * {@link com.shiguang.cache} 的键类里，这里只负责装配。</p>
 *
 * <p>多实例部署时所有节点共享同一份缓存，因此缓存内容只放可重建的派生数据，
 * 写入业务数据后主动清除相关键，避免读到旧值。</p>
 */
@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisCacheManagerBuilderCustomizer cacheManagerCustomizer() {
        Map<String, Duration> ttl = RedisKeys.springCaches().stream()
                .collect(Collectors.toMap(CacheKey::cacheName, RedisKeyPrefix::ttl));
        return builder -> builder
                .cacheDefaults(defaultCacheConfig(Duration.ofMinutes(10)))
                .withInitialCacheConfigurations(ttl.entrySet().stream()
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, e -> defaultCacheConfig(e.getValue()))));
    }

    private RedisCacheConfiguration defaultCacheConfig(Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .prefixCacheNameWith(RedisKeyPrefix.CACHE_ROOT)
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer(cacheObjectMapper())));
    }

    /** 缓存值序列化用的独立 ObjectMapper，不影响接口响应的 JSON 格式。 */
    private ObjectMapper cacheObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.activateDefaultTyping(
                BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("com.shiguang.")
                        .allowIfSubType("java.lang.")
                        .allowIfSubType("java.util.")
                        .allowIfSubType("java.time.")
                        .allowIfSubType("java.math.")
                        .build(),
                // record 是 final 类型，NON_FINAL 不会写入类型信息，必须用 EVERYTHING
                ObjectMapper.DefaultTyping.EVERYTHING,
                JsonTypeInfo.As.PROPERTY);
        return mapper;
    }

    /**
     * 通用 RedisTemplate：键为字符串，值为 JSON。排行榜使用 ZSET，直接调用
     * {@link RedisTemplate#opsForZSet()}。
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        StringRedisSerializer keySerializer = new StringRedisSerializer();
        GenericJackson2JsonRedisSerializer valueSerializer =
                new GenericJackson2JsonRedisSerializer(cacheObjectMapper());
        template.setKeySerializer(keySerializer);
        template.setHashKeySerializer(keySerializer);
        template.setValueSerializer(valueSerializer);
        template.setHashValueSerializer(valueSerializer);
        template.afterPropertiesSet();
        return template;
    }
}
