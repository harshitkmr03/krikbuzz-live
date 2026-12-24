package com.krikbuzz.match;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 80)
    private String teamA;

    @Column(nullable = false, length = 12)
    private String teamAShort;

    @Column(nullable = false, length = 80)
    private String teamB;

    @Column(nullable = false, length = 12)
    private String teamBShort;

    @Column(nullable = false, length = 160)
    private String venue;

    @Column(nullable = false, length = 160)
    private String toss;

    @Column(nullable = false, length = 30)
    private String format = "T20";

    @Column(name = "overs_limit", nullable = false)
    private int oversLimit = 6;

    @Column(nullable = false, length = 30)
    private String status = "LIVE";

    @Column(name = "current_innings", nullable = false)
    private int currentInnings = 1;

    @Column(name = "last_seq", nullable = false)
    private int lastSeq = 0;

    @Column(name = "target_runs")
    private Integer targetRuns;

    @Column(length = 240)
    private String resultText;

    @Column(name = "cycle_number", nullable = false)
    private int cycleNumber = 1;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Match() {}

    public Match(String id, String title, String teamA, String teamAShort,
                 String teamB, String teamBShort, String venue, String toss, int oversLimit) {
        this.id = id;
        this.title = title;
        this.teamA = teamA;
        this.teamAShort = teamAShort;
        this.teamB = teamB;
        this.teamBShort = teamBShort;
        this.venue = venue;
        this.toss = toss;
        this.oversLimit = oversLimit;
        this.status = "LIVE";
        this.currentInnings = 1;
        this.lastSeq = 0;
        this.cycleNumber = 1;
        this.updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getTeamA() { return teamA; }
    public String getTeamAShort() { return teamAShort; }
    public String getTeamB() { return teamB; }
    public String getTeamBShort() { return teamBShort; }
    public String getVenue() { return venue; }
    public String getToss() { return toss; }
    public String getFormat() { return format; }
    public int getOversLimit() { return oversLimit; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getCurrentInnings() { return currentInnings; }
    public void setCurrentInnings(int currentInnings) { this.currentInnings = currentInnings; }
    public int getLastSeq() { return lastSeq; }
    public void setLastSeq(int lastSeq) { this.lastSeq = lastSeq; }
    public Integer getTargetRuns() { return targetRuns; }
    public void setTargetRuns(Integer targetRuns) { this.targetRuns = targetRuns; }
    public String getResultText() { return resultText; }
    public void setResultText(String resultText) { this.resultText = resultText; }
    public int getCycleNumber() { return cycleNumber; }
    public void setCycleNumber(int cycleNumber) { this.cycleNumber = cycleNumber; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
