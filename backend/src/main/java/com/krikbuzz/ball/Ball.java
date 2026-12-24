package com.krikbuzz.ball;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "match_balls",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_balls_match_seq", columnNames = {"match_id", "seq"})
    },
    indexes = {
        @Index(name = "idx_balls_match_seq", columnList = "match_id, seq"),
        @Index(name = "idx_balls_match_innings_over", columnList = "match_id, innings, over_number")
    }
)
public class Ball {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false)
    private int innings;

    /** 1-based over number (e.g., over 1 is legal balls 1..6, displayed 0.1..1.0). */
    @Column(name = "over_number", nullable = false)
    private int overNumber;

    /** Legal ball index within the over (1..6), or current count for illegal deliveries. */
    @Column(name = "ball_in_over", nullable = false)
    private int ballInOver;

    @Column(name = "batting_team", nullable = false, length = 80)
    private String battingTeam;

    @Column(name = "bowling_team", nullable = false, length = 80)
    private String bowlingTeam;

    @Column(nullable = false, length = 80)
    private String batter;

    @Column(name = "non_striker", nullable = false, length = 80)
    private String nonStriker;

    @Column(nullable = false, length = 80)
    private String bowler;

    @Column(nullable = false)
    private int runs;

    @Column(name = "bat_runs", nullable = false)
    private int batRuns;

    @Column(name = "extra_runs", nullable = false)
    private int extraRuns;

    @Column(name = "extra_type", length = 20)
    private String extraType;

    @Column(nullable = false)
    private boolean legal;

    @Column(nullable = false)
    private boolean wicket;

    @Column(name = "wicket_type", length = 24)
    private String wicketType;

    @Column(name = "dismissed_batter", length = 80)
    private String dismissedBatter;

    @Column(name = "team_score", nullable = false)
    private int teamScore;

    @Column(name = "team_wickets", nullable = false)
    private int teamWickets;

    @Column(name = "overs_text", nullable = false, length = 12)
    private String oversText;

    @Column(name = "run_rate", nullable = false)
    private double runRate;

    @Column(name = "over_completed", nullable = false)
    private boolean overCompleted;

    @Column(name = "innings_completed", nullable = false)
    private boolean inningsCompleted;

    @Column(name = "match_completed", nullable = false)
    private boolean matchCompleted;

    @Column(length = 420)
    private String commentary;

    @Column(name = "commentary_source", length = 30)
    private String commentarySource;

    @Column(name = "short_code", nullable = false, length = 10)
    private String shortCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public Ball() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id != null ? id : UUID.randomUUID().toString(); }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }
    public int getInnings() { return innings; }
    public void setInnings(int innings) { this.innings = innings; }
    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public int getBallInOver() { return ballInOver; }
    public void setBallInOver(int ballInOver) { this.ballInOver = ballInOver; }
    public String getBattingTeam() { return battingTeam; }
    public void setBattingTeam(String battingTeam) { this.battingTeam = battingTeam; }
    public String getBowlingTeam() { return bowlingTeam; }
    public void setBowlingTeam(String bowlingTeam) { this.bowlingTeam = bowlingTeam; }
    public String getBatter() { return batter; }
    public void setBatter(String batter) { this.batter = batter; }
    public String getNonStriker() { return nonStriker; }
    public void setNonStriker(String nonStriker) { this.nonStriker = nonStriker; }
    public String getBowler() { return bowler; }
    public void setBowler(String bowler) { this.bowler = bowler; }
    public int getRuns() { return runs; }
    public void setRuns(int runs) { this.runs = runs; }
    public int getBatRuns() { return batRuns; }
    public void setBatRuns(int batRuns) { this.batRuns = batRuns; }
    public int getExtraRuns() { return extraRuns; }
    public void setExtraRuns(int extraRuns) { this.extraRuns = extraRuns; }
    public String getExtraType() { return extraType; }
    public void setExtraType(String extraType) { this.extraType = extraType; }
    public boolean isLegal() { return legal; }
    public void setLegal(boolean legal) { this.legal = legal; }
    public boolean isWicket() { return wicket; }
    public void setWicket(boolean wicket) { this.wicket = wicket; }
    public String getWicketType() { return wicketType; }
    public void setWicketType(String wicketType) { this.wicketType = wicketType; }
    public String getDismissedBatter() { return dismissedBatter; }
    public void setDismissedBatter(String dismissedBatter) { this.dismissedBatter = dismissedBatter; }
    public int getTeamScore() { return teamScore; }
    public void setTeamScore(int teamScore) { this.teamScore = teamScore; }
    public int getTeamWickets() { return teamWickets; }
    public void setTeamWickets(int teamWickets) { this.teamWickets = teamWickets; }
    public String getOversText() { return oversText; }
    public void setOversText(String oversText) { this.oversText = oversText; }
    public double getRunRate() { return runRate; }
    public void setRunRate(double runRate) { this.runRate = runRate; }
    public boolean isOverCompleted() { return overCompleted; }
    public void setOverCompleted(boolean overCompleted) { this.overCompleted = overCompleted; }
    public boolean isInningsCompleted() { return inningsCompleted; }
    public void setInningsCompleted(boolean inningsCompleted) { this.inningsCompleted = inningsCompleted; }
    public boolean isMatchCompleted() { return matchCompleted; }
    public void setMatchCompleted(boolean matchCompleted) { this.matchCompleted = matchCompleted; }
    public String getCommentary() { return commentary; }
    public void setCommentary(String commentary) { this.commentary = commentary; }
    public String getCommentarySource() { return commentarySource; }
    public void setCommentarySource(String commentarySource) { this.commentarySource = commentarySource; }
    public String getShortCode() { return shortCode; }
    public void setShortCode(String shortCode) { this.shortCode = shortCode; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
