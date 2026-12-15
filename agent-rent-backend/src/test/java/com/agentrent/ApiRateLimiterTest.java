package com.agentrent;

import com.agentrent.common.ApiRateLimiter;
import com.agentrent.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.*;

class ApiRateLimiterTest {

    @Test
    void enforcesPerMinuteWindowLimitInLocalMode() {
        ObjectProvider<StringRedisTemplate> emptyProvider = new ObjectProvider<>() {
            @Override
            public StringRedisTemplate getObject(Object... args) {
                return null;
            }

            @Override
            public StringRedisTemplate getIfAvailable() {
                return null;
            }

            @Override
            public StringRedisTemplate getIfUnique() {
                return null;
            }

            @Override
            public StringRedisTemplate getObject() {
                return null;
            }
        };

        ApiRateLimiter limiter = new ApiRateLimiter(emptyProvider, "local", 3);
        assertDoesNotThrow(() -> limiter.checkLimit("ar-key-1"));
        assertDoesNotThrow(() -> limiter.checkLimit("ar-key-1"));
        assertDoesNotThrow(() -> limiter.checkLimit("ar-key-1"));

        BusinessException ex = assertThrows(BusinessException.class, () -> limiter.checkLimit("ar-key-1"));
        assertEquals(429, ex.getCode());

        assertDoesNotThrow(() -> limiter.checkLimit("ar-key-2"));
    }
}
