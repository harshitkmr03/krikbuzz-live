package com.krikbuzz.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Pub/Sub abstraction for WebSocket fan-out.
 * - Single-instance mode (default): broadcasts directly in memory (<5ms).
 * - Multi-instance mode (G1, REDIS_ENABLED=true): broadcasts locally immediately AND
 *   publishes to Redis Pub/Sub so peer instances fan out to their own WS clients.
 */
@Service
public class WsMessageBus {

    private static final Logger log = LoggerFactory.getLogger(WsMessageBus.class);

    public record Envelope(String originInstance, String matchId, String eventType, Integer seq, String payloadJson) {}

    private final AppProperties props;
    private final ObjectMapper objectMapper;
    private volatile Consumer<Envelope> localSubscriber;
    private volatile Consumer<String> redisPublisher;

    public WsMessageBus(AppProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
    }

    public void registerLocalSubscriber(Consumer<Envelope> subscriber) {
        this.localSubscriber = subscriber;
    }

    public void registerRedisPublisher(Consumer<String> publisher) {
        this.redisPublisher = publisher;
    }

    public void publish(String matchId, String eventType, Integer seq, Map<String, Object> payload) {
        try {
            Map<String, Object> copy = new LinkedHashMap<>(payload);
            copy.putIfAbsent("type", eventType);
            copy.putIfAbsent("matchId", matchId);
            String payloadJson = objectMapper.writeValueAsString(copy);
            Envelope env = new Envelope(props.getInstanceId(), matchId, eventType, seq, payloadJson);

            // 1. Immediate local fan-out (<5ms)
            deliverLocal(env);

            // 2. Optional cross-instance Redis Pub/Sub fan-out (G1)
            Consumer<String> pub = this.redisPublisher;
            if (pub != null) {
                String wrapped = objectMapper.writeValueAsString(env);
                pub.accept(wrapped);
            }
        } catch (Exception ex) {
            log.warn("Failed to publish WS event type={} matchId={}: {}", eventType, matchId, ex.getMessage());
        }
    }

    /** Called by RedisPubSubBridge when another instance publishes an event. */
    public void onRemoteMessage(String rawEnvelopeJson) {
        try {
            Envelope env = objectMapper.readValue(rawEnvelopeJson, Envelope.class);
            if (props.getInstanceId().equals(env.originInstance())) {
                return; // Skip self-echo; already fanned out locally.
            }
            deliverLocal(env);
        } catch (Exception ex) {
            log.warn("Failed to process remote Redis WS envelope: {}", ex.getMessage());
        }
    }

    private void deliverLocal(Envelope env) {
        Consumer<Envelope> sub = this.localSubscriber;
        if (sub != null) {
            sub.accept(env);
        }
    }
}
