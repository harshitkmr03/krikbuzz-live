package com.krikbuzz.prediction;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "predictions",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_predictions_user_over", columnNames = {"match_id", "cycle_number", "innings", "over_number", "user_id"})
    },
    indexes = {
        @Index(name = "idx_predictions_match_over", columnList = "match_id, cycle_number, innings, over_number"),
        @Index(name = "idx_predictions_match_user", columnList = "match_id, user_id")
    }
)
public class Prediction {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "cycle_number", nullable = false, columnDefinition = "integer default 1")
    private int cycleNumber = 1;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "user_name", nullable = false, length = 120)
    private String userName;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(nullable = false, length = 10)
    private String bucket;

    @Column(nullable = false)
    private boolean scored = false;

    @Column(name = "actual_runs")
    private Integer actualRuns;

    @Column(name = "actual_bucket", length = 10)
    private String actualBucket;

    @Column(nullable = false)
    private int points = 0;

    @Column(length = 16)
    private String outcome = "pending";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public Prediction() {}

    public Prediction(String matchId, int cycleNumber, String userId, String userName, int innings, int overNumber, String bucket) {
        this.id = UUID.randomUUID().toString();
        this.matchId = matchId;
        this.cycleNumber = cycleNumber;
        this.userId = userId;
        this.userName = userName;
        this.innings = innings;
        this.overNumber = overNumber;
        this.bucket = bucket;
        this.scored = false;
        this.points = 0;
        this.outcome = "pending";
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getMatchId() { return matchId; }
    public int getCycleNumber() { return cycleNumber; }
    public String getUserId() { return userId; }
    public String getUserName() { return userName; }
    public int getInnings() { return innings; }
    public int getOverNumber() { return overNumber; }
    public String getBucket() { return bucket; }
    public boolean isScored() { return scored; }
    public void setScored(boolean scored) { this.scored = scored; }
    public Integer getActualRuns() { return actualRuns; }
    public void setActualRuns(Integer actualRuns) { this.actualRuns = actualRuns; }
    public String getActualBucket() { return actualBucket; }
    public void setActualBucket(String actualBucket) { this.actualBucket = actualBucket; }
    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public Instant getCreatedAt() { return createdAt; }
}
