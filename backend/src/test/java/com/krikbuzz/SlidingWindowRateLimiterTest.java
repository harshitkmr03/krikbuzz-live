package com.krikbuzz;

import com.krikbuzz.chat.SlidingWindowRateLimiter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SlidingWindowRateLimiterTest {

    @Test
    void allowsFiveMessagesPerTenSecondsAndBlocksSixth() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(5, 10_000L);
        long t0 = 1_000_000L;

        for (int i = 0; i < 5; i++) {
            var res = limiter.tryAcquire("demo:user1", t0 + i * 500L);
            assertTrue(res.allowed(), "Message " + (i + 1) + " should be allowed");
        }

        // 6th message within 10s window is blocked
        var blocked = limiter.tryAcquire("demo:user1", t0 + 3_000L);
        assertFalse(blocked.allowed());
        assertTrue(blocked.retryAfterSeconds() >= 1);

        // Different user is completely unaffected
        assertTrue(limiter.tryAcquire("demo:user2", t0 + 3_000L).allowed());

        // After 10s slide past the first message, another message is allowed
        assertTrue(limiter.tryAcquire("demo:user1", t0 + 10_001L).allowed());
    }

    @Test
    void usesDistributedBackendWhenConfiguredAndFallsBackOnError() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(5, 10_000L);
        limiter.registerDistributedBackend((key, now) -> new SlidingWindowRateLimiter.RateLimitResult(false, 7, 0));
        assertTrue(limiter.isDistributed());

        var blocked = limiter.tryAcquire("demo:u1", 1000L);
        assertFalse(blocked.allowed());
        assertEquals(7, blocked.retryAfterSeconds());

        // If Redis throws temporarily, falls back seamlessly to local window
        limiter.registerDistributedBackend((key, now) -> { throw new RuntimeException("Redis down"); });
        assertTrue(limiter.tryAcquire("demo:u1", 2000L).allowed());
    }
}
