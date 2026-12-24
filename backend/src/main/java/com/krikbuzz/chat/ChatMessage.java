package com.krikbuzz.chat;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "chat_messages",
    indexes = {
        @Index(name = "idx_chat_match_time", columnList = "match_id, created_at")
    }
)
public class ChatMessage {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "user_name", nullable = false, length = 120)
    private String userName;

    @Column(name = "user_role", nullable = false, length = 16)
    private String userRole;

    @Column(nullable = false, length = 400)
    private String text;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public ChatMessage() {}

    public ChatMessage(String matchId, String userId, String userName, String userRole, String text) {
        this.id = UUID.randomUUID().toString();
        this.matchId = matchId;
        this.userId = userId;
        this.userName = userName;
        this.userRole = userRole;
        this.text = text;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getMatchId() { return matchId; }
    public String getUserId() { return userId; }
    public String getUserName() { return userName; }
    public String getUserRole() { return userRole; }
    public String getText() { return text; }
    public Instant getCreatedAt() { return createdAt; }
}
