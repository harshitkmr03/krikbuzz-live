package com.krikbuzz.ai;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "innings_summaries",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_summary_match_innings", columnNames = {"match_id", "innings"})
    }
)
public class InningsSummary {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(nullable = false)
    private int innings;

    @Column(name = "batting_team", nullable = false, length = 80)
    private String battingTeam;

    @Column(nullable = false)
    private int runs;

    @Column(nullable = false)
    private int wickets;

    @Column(name = "overs_text", nullable = false, length = 12)
    private String oversText;

    @Column(name = "run_rate", nullable = false)
    private double runRate;

    @Column(nullable = false, length = 600)
    private String summary;

    @Column(nullable = false, length = 1200)
    private String highlightsJoined;

    @Column(nullable = false, length = 30)
    private String source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public InningsSummary() {}

    public InningsSummary(String matchId, int innings, String battingTeam, int runs, int wickets,
                          String oversText, double runRate, String summary, String highlightsJoined, String source) {
        this.id = UUID.randomUUID().toString();
        this.matchId = matchId;
        this.innings = innings;
        this.battingTeam = battingTeam;
        this.runs = runs;
        this.wickets = wickets;
        this.oversText = oversText;
        this.runRate = runRate;
        this.summary = summary;
        this.highlightsJoined = highlightsJoined;
        this.source = source;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getMatchId() { return matchId; }
    public int getInnings() { return innings; }
    public String getBattingTeam() { return battingTeam; }
    public int getRuns() { return runs; }
    public int getWickets() { return wickets; }
    public String getOversText() { return oversText; }
    public double getRunRate() { return runRate; }
    public String getSummary() { return summary; }
    public String getHighlightsJoined() { return highlightsJoined; }
    public String getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }
}
