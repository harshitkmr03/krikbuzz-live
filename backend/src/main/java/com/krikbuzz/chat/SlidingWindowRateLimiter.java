package com.krikbuzz.chat;

import com.krikbuzz.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * Thread-safe sliding-window rate limiter (same pattern as SALTA brute-force protection).
 * Enforces max 5 messages per 10 seconds per (matchId, userId).
 *
 * Scaling (G1):
 * - Default single-instance: synchronized in-memory ArrayDeque window.
 * - Multi-instance (REDIS_ENABLED=true): RedisPubSubBridge attaches an atomic Redis Lua
 *   sorted-set sliding window so spammers cannot bypass the limit across app-1 & app-2!
 *   Falls back gracefully to the in-memory limiter if Redis is unreachable.
 */
@Component
public class SlidingWindowRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(SlidingWindowRateLimiter.class);

    public record RateLimitResult(boolean allowed, long retryAfterSeconds, int remaining) {}

    private final int maxMessages;
    private final long windowMs;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();
    private volatile BiFunction<String, Long, RateLimitResult> distributedCheck;

    @Autowired
    public SlidingWindowRateLimiter(AppProperties props) {
        this(props.getChat().getMaxMessages(), props.getChat().getWindowSeconds() * 1000L);
    }

    public SlidingWindowRateLimiter(int maxMessages, long windowMs) {
        this.maxMessages = maxMessages;
        this.windowMs = windowMs;
    }

    public int getMaxMessages() { return maxMessages; }
    public long getWindowMs() { return windowMs; }

    /** Registers an optional distributed (Redis Lua) sliding-window evaluator. */
    public void registerDistributedBackend(BiFunction<String, Long, RateLimitResult> backend) {
        this.distributedCheck = backend;
    }

    public boolean isDistributed() {
        return this.distributedCheck != null;
    }

    public RateLimitResult tryAcquire(String key) {
        return tryAcquire(key, System.currentTimeMillis());
    }

    public RateLimitResult tryAcquire(String key, long nowMs) {
        BiFunction<String, Long, RateLimitResult> remote = this.distributedCheck;
        if (remote != null) {
            try {
                RateLimitResult res = remote.apply(key, nowMs);
                if (res != null) {
                    return res;
                }
            } catch (Exception ex) {
                log.warn("Distributed rate limiter error ({}); falling back to in-memory window.", ex.getMessage());
            }
        }
        return tryAcquireLocal(key, nowMs);
    }

    public RateLimitResult tryAcquireLocal(String key, long nowMs) {
        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            long cutoff = nowMs - windowMs;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxMessages) {
                long oldest = timestamps.peekFirst();
                long waitMs = Math.max(1000L, (oldest + windowMs) - nowMs);
                long retryAfter = (long) Math.ceil(waitMs / 1000.0);
                return new RateLimitResult(false, retryAfter, 0);
            }
            timestamps.addLast(nowMs);
            return new RateLimitResult(true, 0, maxMessages - timestamps.size());
        }
    }

    public void reset() {
        buckets.clear();
    }
}
