package com.krikbuzz.match;

import com.krikbuzz.match.ScorecardCalculator.InningsCard;
import java.time.Instant;
import java.util.List;

public class MatchStateDtos {

    public record ActivePlayer(String name, int runs, int balls, int fours, int sixes, double strikeRate) {}

    public record ActiveBowler(String name, String overs, int runsConceded, int wickets, double economy) {}

    public record MatchSummaryDto(
            String id,
            String title,
            String teamA,
            String teamAShort,
            String teamB,
            String teamBShort,
            String venue,
            String toss,
            String format,
            int oversLimit,
            String status,
            int currentInnings,
            int lastSeq,
            int score,
            int wickets,
            int legalBalls,
            String overs,
            double runRate,
            Double requiredRunRate,
            Integer targetRuns,
            Integer runsNeeded,
            Integer ballsRemaining,
            String battingTeam,
            String bowlingTeam,
            String resultText,
            int currentOver,
            int nextPredictableOver,
            int cycleNumber,
            List<String> recentBalls,
            ActivePlayer striker,
            ActivePlayer nonStriker,
            ActiveBowler bowler,
            Instant updatedAt
    ) {}

    public record ScorecardResponse(
            MatchSummaryDto match,
            List<InningsCard> innings
    ) {}

    public record MatchesResponse(List<MatchSummaryDto> matches) {}
}
