package com.agentrent.common;

import java.time.Duration;

/**
 * 统一缓存抽象接口
 */
public interface CacheStore {

    <T> T get(String key, Class<T> clazz);

    void set(String key, Object value, Duration ttl);

    void delete(String key);
}
