package org.budget.transactionservice.cache;

import org.budget.commonaudit.cache.RedisJsonCache;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

/**
 * Кэши transactionservice в Redis (ЛР7):
 * categories:all          — справочник категорий, меняется только миграциями (TTL 1 ч);
 * roles:{groupId}         — роли участников группы из groupservice (TTL 60 с, сброс по событиям Kafka);
 * group-info:{groupId}    — валюта и настройки группы (TTL 1 ч, сброс по group.updated и group.deleted).
 */
@Configuration
public class CacheConfig {
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final boolean inMemory;

    public CacheConfig(StringRedisTemplate redis, ObjectMapper json, @Value("${app.cache.store:redis}") String store) {
        this.redis = redis;
        this.json = json;
        this.inMemory = "memory".equals(store);
    }

    @Bean
    public RedisJsonCache categoryCache(@Value("${app.cache.categories-ttl-seconds:3600}") long ttl) {
        return cache("categories", ttl);
    }

    @Bean
    public RedisJsonCache roleCache(@Value("${app.cache.roles-ttl-seconds:60}") long ttl) {
        return cache("roles", ttl);
    }

    @Bean
    public RedisJsonCache groupCache(@Value("${app.cache.groups-ttl-seconds:3600}") long ttl) {
        return cache("group-info", ttl);
    }

    private RedisJsonCache cache(String name, long ttlSeconds) {
        return inMemory ? RedisJsonCache.inMemory(json, name) : new RedisJsonCache(redis, json, name, Duration.ofSeconds(ttlSeconds));
    }
}
