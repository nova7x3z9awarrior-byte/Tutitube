package com.liskovsoft.youtubeapi.cache;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded LRU memory cache with per-entry TTL eviction to prevent redundant network calls
 * and unbounded heap growth.
 */
public final class SimpleLruCache<K, V> {
    private static final class CacheEntry<V> {
        final V value;
        final long expiresAtMs;

        CacheEntry(V value, long expiresAtMs) {
            this.value = value;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final int mMaxEntries;
    private final long mTtlMs;
    private final LinkedHashMap<K, CacheEntry<V>> mMap;

    public SimpleLruCache(int maxEntries, long ttlMs) {
        mMaxEntries = Math.max(1, maxEntries);
        mTtlMs = Math.max(1_000L, ttlMs);
        mMap = new LinkedHashMap<K, CacheEntry<V>>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, CacheEntry<V>> eldest) {
                return size() > mMaxEntries;
            }
        };
    }

    public synchronized V get(K key, long nowMs) {
        CacheEntry<V> entry = mMap.get(key);
        if (entry == null) {
            return null;
        }
        if (nowMs >= entry.expiresAtMs) {
            mMap.remove(key);
            return null;
        }
        return entry.value;
    }

    public synchronized void put(K key, V value, long nowMs) {
        if (key == null || value == null) {
            return;
        }
        mMap.put(key, new CacheEntry<>(value, nowMs + mTtlMs));
    }

    public synchronized int size() {
        return mMap.size();
    }

    public synchronized void clear() {
        mMap.clear();
    }
}
