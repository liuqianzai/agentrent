package com.agentrent.common;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 开放网关 API Key 固定分钟窗口限流器（支持本地内存与 Redis 双模式）
 */
@Component
public class ApiRateLimiter {

    private final StringRedisTemplate redisTemplate;
    private final String cacheType;
    private final int defaultLimitPerMinute;
    private final Map<String, WindowCounter> localCounters = new ConcurrentHashMap<>();

    public ApiRateLimiter(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            @Value("${app.cache.type:local}") String cacheType,
            @Value("${app.gateway.rate-limit-per-minute:60}") int defaultLimitPerMinute) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.cacheType = cacheType;
        this.defaultLimitPerMinute = defaultLimitPerMinute;
    }

    public void checkLimit(String apiKey) {
        checkLimit(apiKey, defaultLimitPerMinute);
    }

    public void checkLimit(String apiKey, int limitPerMinute) {
        if (limitPerMinute <= 0 || apiKey == null) {
            return;
        }
        long currentMinute = System.currentTimeMillis() / 60_000L;
        if ("redis".equalsIgnoreCase(cacheType) && redisTemplate != null) {
            String redisKey = "ar:ratelimit:" + apiKey + ":" + currentMinute;
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count != null && count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofSeconds(65));
            }
            if (count != null && count > limitPerMinute) {
                throw new BusinessException(429, "API Key 调用频率超限，请稍后重试");
            }
            return;
        }

        if (localCounters.size() > 10_000) {
            localCounters.entrySet().removeIf(entry -> entry.getValue().minute() < currentMinute);
        }
        WindowCounter counter = localCounters.compute(apiKey, (k, existing) -> {
            if (existing == null || existing.minute() != currentMinute) {
                return new WindowCounter(currentMinute, new AtomicInteger(0));
            }
            return existing;
        });
        if (counter.count().incrementAndGet() > limitPerMinute) {
            throw new BusinessException(429, "API Key 调用频率超限，请稍后重试");
        }
    }

    private record WindowCounter(long minute, AtomicInteger count) {
    }
}
