package com.krikbuzz.ball;

import java.time.Instant;
import java.util.List;

public class BallDtos {

    public record BallDto(
            String id,
            String matchId,
            int seq,
            int innings,
            int over,
            int ballInOver,
            String battingTeam,
            String bowlingTeam,
            String batter,
            String nonStriker,
            String bowler,
            int runs,
            int batRuns,
            int extraRuns,
            String extraType,
            boolean legal,
            boolean wicket,
            String wicketType,
            String dismissedBatter,
            int teamScore,
            int teamWickets,
            String overs,
            double runRate,
            boolean overCompleted,
            boolean inningsCompleted,
            boolean matchCompleted,
            String commentary,
            String commentarySource,
            String shortCode,
            Instant timestamp
    ) {
        public static BallDto from(Ball b) {
            return new BallDto(
                    b.getId(),
                    b.getMatchId(),
                    b.getSeq(),
                    b.getInnings(),
                    b.getOverNumber(),
                    b.getBallInOver(),
                    b.getBattingTeam(),
                    b.getBowlingTeam(),
                    b.getBatter(),
                    b.getNonStriker(),
                    b.getBowler(),
                    b.getRuns(),
                    b.getBatRuns(),
                    b.getExtraRuns(),
                    b.getExtraType(),
                    b.isLegal(),
                    b.isWicket(),
                    b.getWicketType(),
                    b.getDismissedBatter(),
                    b.getTeamScore(),
                    b.getTeamWickets(),
                    b.getOversText(),
                    b.getRunRate(),
                    b.isOverCompleted(),
                    b.isInningsCompleted(),
                    b.isMatchCompleted(),
                    b.getCommentary(),
                    b.getCommentarySource(),
                    b.getShortCode(),
                    b.getCreatedAt()
            );
        }
    }

    public record BallsResponse(String matchId, int since, int latestSeq, List<BallDto> balls) {}

    /** Optional admin body for POST /api/matches/:id/simulate */
    public record SimulateBallRequest(
            Integer runs,
            Boolean wicket,
            String extraType,
            String wicketType,
            String action
    ) {}
}
