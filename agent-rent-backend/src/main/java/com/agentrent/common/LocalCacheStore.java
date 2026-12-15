package com.agentrent.common;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本地内存缓存实现（默认无需启动 Redis 即可运行）
 */
@Component
@ConditionalOnProperty(name = "app.cache.type", havingValue = "local", matchIfMissing = true)
public class LocalCacheStore implements CacheStore {

    private final Map<String, CacheEntry> store = new ConcurrentHashMap<>();

    @Override
    public <T> T get(String key, Class<T> clazz) {
        CacheEntry entry = store.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.expireAtMillis() > 0 && System.currentTimeMillis() > entry.expireAtMillis()) {
            store.remove(key);
            return null;
        }
        return clazz.cast(entry.value());
    }

    @Override
    public void set(String key, Object value, Duration ttl) {
        long expireAt = ttl != null ? System.currentTimeMillis() + ttl.toMillis() : -1L;
        store.put(key, new CacheEntry(value, expireAt));
    }

    @Override
    public void delete(String key) {
        store.remove(key);
    }

    private record CacheEntry(Object value, long expireAtMillis) {
    }
}
