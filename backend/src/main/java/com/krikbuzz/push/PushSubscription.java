package com.krikbuzz.push;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "push_subscriptions",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_push_endpoint", columnNames = "endpoint")
    }
)
public class PushSubscription {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(nullable = false, length = 700)
    private String endpoint;

    @Column(nullable = false, length = 200)
    private String p256dh;

    @Column(nullable = false, length = 120)
    private String auth;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public PushSubscription() {}

    public PushSubscription(String userId, String matchId, String endpoint, String p256dh, String auth) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.matchId = matchId;
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getMatchId() { return matchId; }
    public String getEndpoint() { return endpoint; }
    public String getP256dh() { return p256dh; }
    public String getAuth() { return auth; }
    public Instant getCreatedAt() { return createdAt; }
}
