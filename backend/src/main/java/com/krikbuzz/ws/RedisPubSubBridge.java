package com.krikbuzz.ws;

import com.krikbuzz.chat.SlidingWindowRateLimiter;
import com.krikbuzz.chat.SlidingWindowRateLimiter.RateLimitResult;
import com.krikbuzz.config.AppProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Optional Redis Pub/Sub & distributed rate-limiter bridge (G1).
 * Connects cleanly only when REDIS_ENABLED=true and REDIS_URL is configured.
 * 1) Fans out WebSocket events across 2+ Spring Boot instances.
 * 2) Upgrades SlidingWindowRateLimiter to an atomic Redis Lua sorted-set script
 *    so chat limits stay exact across all instances!
 */
@Component
public class RedisPubSubBridge {

    private static final Logger log = LoggerFactory.getLogger(RedisPubSubBridge.class);

    // Atomic sliding-window Lua script using a Redis Sorted Set (ZSET).
    // Returns: { allowed (1|0), retryAfterSeconds, remaining }
    private static final DefaultRedisScript<List> SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>("""
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local window = tonumber(ARGV[2])
            local limit = tonumber(ARGV[3])
            local member = ARGV[4]

            redis.call('ZREMRANGEBYSCORE', key, '-inf', now - window)
            local count = redis.call('ZCARD', key)

            if count >= limit then
                local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
                local retryMs = 1000
                if oldest and #oldest >= 2 then
                    retryMs = math.max(1000, (tonumber(oldest[2]) + window) - now)
                end
                local retrySec = math.ceil(retryMs / 1000)
                return {0, retrySec, 0}
            end

            redis.call('ZADD', key, now, member)
            redis.call('PEXPIRE', key, window + 1000)
            return {1, 0, limit - (count + 1)}
            """, List.class);

    private final AppProperties props;
    private final WsMessageBus messageBus;
    private final SlidingWindowRateLimiter rateLimiter;
    private LettuceConnectionFactory connectionFactory;
    private RedisMessageListenerContainer listenerContainer;

    public RedisPubSubBridge(AppProperties props,
                             WsMessageBus messageBus,
                             SlidingWindowRateLimiter rateLimiter) {
        this.props = props;
        this.messageBus = messageBus;
        this.rateLimiter = rateLimiter;
    }

    @PostConstruct
    public void init() {
        if (!props.getRedis().isEnabled() || props.getRedis().getUrl() == null || props.getRedis().getUrl().isBlank()) {
            log.info("Redis Pub/Sub disabled — running in single-instance in-memory WS fan-out mode.");
            return;
        }
        try {
            URI uri = URI.create(props.getRedis().getUrl().trim());
            RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(uri.getHost(), uri.getPort() > 0 ? uri.getPort() : 6379);
            if (uri.getUserInfo() != null && uri.getUserInfo().contains(":")) {
                String[] parts = uri.getUserInfo().split(":", 2);
                if (!parts[0].isEmpty()) {
                    config.setUsername(parts[0]);
                }
                config.setPassword(parts[1]);
            } else if (uri.getUserInfo() != null && !uri.getUserInfo().isEmpty()) {
                config.setPassword(uri.getUserInfo());
            }

            LettuceClientConfiguration.LettuceClientConfigurationBuilder clientBuilder =
                    LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(3));
            if ("rediss".equalsIgnoreCase(uri.getScheme())) {
                clientBuilder.useSsl();
            }

            this.connectionFactory = new LettuceConnectionFactory(config, clientBuilder.build());
            this.connectionFactory.afterPropertiesSet();

            StringRedisTemplate template = new StringRedisTemplate(this.connectionFactory);
            String channel = props.getRedis().getChannel();

            this.listenerContainer = new RedisMessageListenerContainer();
            this.listenerContainer.setConnectionFactory(this.connectionFactory);
            this.listenerContainer.addMessageListener(
                    (message, pattern) -> messageBus.onRemoteMessage(new String(message.getBody(), StandardCharsets.UTF_8)),
                    new ChannelTopic(channel)
            );
            this.listenerContainer.afterPropertiesSet();
            this.listenerContainer.start();

            messageBus.registerRedisPublisher(payload -> {
                try {
                    template.convertAndSend(channel, payload);
                } catch (Exception ex) {
                    log.warn("Redis publish error (local delivery unaffected): {}", ex.getMessage());
                }
            });

            // Upgrade chat sliding-window rate limiter to atomic Redis Lua sorted-set across instances
            rateLimiter.registerDistributedBackend((key, nowMs) -> {
                String redisKey = "krikbuzz:rl:" + key;
                String member = nowMs + "-" + UUID.randomUUID();
                @SuppressWarnings("unchecked")
                List<Object> out = template.execute(
                        SLIDING_WINDOW_SCRIPT,
                        List.of(redisKey),
                        String.valueOf(nowMs),
                        String.valueOf(rateLimiter.getWindowMs()),
                        String.valueOf(rateLimiter.getMaxMessages()),
                        member
                );
                if (out == null || out.size() < 3) {
                    return null;
                }
                boolean allowed = Long.parseLong(String.valueOf(out.get(0))) == 1L;
                long retryAfter = Long.parseLong(String.valueOf(out.get(1)));
                int remaining = Integer.parseInt(String.valueOf(out.get(2)));
                return new RateLimitResult(allowed, retryAfter, remaining);
            });

            log.info("Redis Pub/Sub + Lua distributed rate limiter connected on channel '{}' for instance '{}'.",
                    channel, props.getInstanceId());
        } catch (Exception ex) {
            log.warn("Redis Pub/Sub failed to initialize ({}); continuing with local in-memory fan-out.", ex.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        try {
            if (listenerContainer != null) listenerContainer.stop();
            if (connectionFactory != null) connectionFactory.destroy();
        } catch (Exception ignored) {
        }
    }
}
