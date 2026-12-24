package com.krikbuzz.match;

import com.krikbuzz.ball.Ball;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Pure, deterministic cricket scorecard engine.
 * Every number shown in the UI and fed to Ask the Match AI originates here.
 */
public final class ScorecardCalculator {

    private ScorecardCalculator() {}

    public static String formatOvers(int legalBalls) {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public static double computeRunRate(int totalRuns, int legalBalls) {
        if (legalBalls <= 0) {
            return 0.0;
        }
        double rr = (totalRuns * 6.0) / legalBalls;
        return round2(rr);
    }

    public static double computeStrikeRate(int runs, int ballsFaced) {
        if (ballsFaced <= 0) {
            return 0.0;
        }
        return round2((runs * 100.0) / ballsFaced);
    }

    public static double computeEconomy(int runsConceded, int legalBalls) {
        if (legalBalls <= 0) {
            return 0.0;
        }
        return round2((runsConceded * 6.0) / legalBalls);
    }

    public static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public record BatterStat(
            String name,
            int runs,
            int balls,
            int fours,
            int sixes,
            double strikeRate,
            boolean out,
            String dismissal
    ) {}

    public record BowlerStat(
            String name,
            int legalBalls,
            String overs,
            int runsConceded,
            int wickets,
            int wides,
            int noBalls,
            double economy
    ) {}

    public record FallOfWicket(
            int wicketNumber,
            int score,
            String overs,
            String batter,
            String wicketType
    ) {}

    public record OverSummary(
            int innings,
            int over,
            int runs,
            int wickets,
            int legalBalls,
            List<String> pills
    ) {}

    public record InningsCard(
            int innings,
            String battingTeam,
            String bowlingTeam,
            int runs,
            int wickets,
            int legalBalls,
            String overs,
            double runRate,
            int extras,
            int wides,
            int noBalls,
            int byes,
            int legByes,
            int fours,
            int sixes,
            List<BatterStat> batters,
            List<BowlerStat> bowlers,
            List<FallOfWicket> fallOfWickets,
            List<OverSummary> oversList
    ) {}

    public static InningsCard buildInningsCard(int innings, String defaultBatTeam, String defaultBowlTeam, List<Ball> allBalls) {
        List<Ball> balls = allBalls.stream().filter(b -> b.getInnings() == innings).toList();
        String batTeam = balls.isEmpty() ? defaultBatTeam : balls.get(0).getBattingTeam();
        String bowlTeam = balls.isEmpty() ? defaultBowlTeam : balls.get(0).getBowlingTeam();

        int totalRuns = 0;
        int totalWickets = 0;
        int legalBalls = 0;
        int wides = 0;
        int noBalls = 0;
        int byes = 0;
        int legByes = 0;
        int fours = 0;
        int sixes = 0;

        Map<String, BatterAcc> batters = new LinkedHashMap<>();
        Map<String, BowlerAcc> bowlers = new LinkedHashMap<>();
        List<FallOfWicket> fow = new ArrayList<>();
        Map<Integer, OverAcc> oversMap = new TreeMap<>();

        for (Ball b : balls) {
            totalRuns += b.getRuns();
            if (b.isLegal()) {
                legalBalls++;
            }

            String extra = b.getExtraType();
            boolean isWide = "wide".equalsIgnoreCase(extra);
            boolean isNoBall = "noball".equalsIgnoreCase(extra);
            boolean isBye = "bye".equalsIgnoreCase(extra);
            boolean isLegBye = "legbye".equalsIgnoreCase(extra);

            if (isWide) wides += b.getExtraRuns();
            if (isNoBall) noBalls += b.getExtraRuns();
            if (isBye) byes += b.getExtraRuns();
            if (isLegBye) legByes += b.getExtraRuns();

            if (b.getBatRuns() == 4) fours++;
            if (b.getBatRuns() == 6) sixes++;

            BatterAcc bat = batters.computeIfAbsent(b.getBatter(), BatterAcc::new);
            batters.computeIfAbsent(b.getNonStriker(), BatterAcc::new);
            if (!isWide) {
                bat.balls++;
            }
            bat.runs += b.getBatRuns();
            if (b.getBatRuns() == 4) bat.fours++;
            if (b.getBatRuns() == 6) bat.sixes++;

            BowlerAcc bowl = bowlers.computeIfAbsent(b.getBowler(), BowlerAcc::new);
            if (b.isLegal()) {
                bowl.legalBalls++;
            }
            if (isWide) {
                bowl.wides++;
                bowl.runs += b.getRuns();
            } else if (isNoBall) {
                bowl.noBalls++;
                bowl.runs += b.getRuns();
            } else if (isBye || isLegBye) {
                // Byes and leg-byes are not charged to the bowler.
            } else {
                bowl.runs += b.getRuns();
            }

            if (b.isWicket()) {
                totalWickets++;
                String dismissed = b.getDismissedBatter() != null ? b.getDismissedBatter() : b.getBatter();
                BatterAcc outBat = batters.computeIfAbsent(dismissed, BatterAcc::new);
                outBat.out = true;
                String wt = b.getWicketType() != null ? b.getWicketType() : "out";
                outBat.dismissal = switch (wt) {
                    case "bowled" -> "b " + b.getBowler();
                    case "caught" -> "c & b " + b.getBowler();
                    case "lbw" -> "lbw b " + b.getBowler();
                    case "stumped" -> "st b " + b.getBowler();
                    case "runout" -> "run out";
                    default -> wt;
                };
                if (!"runout".equalsIgnoreCase(wt)) {
                    bowl.wickets++;
                }
                fow.add(new FallOfWicket(totalWickets, b.getTeamScore(), b.getOversText(), dismissed, wt));
            }

            OverAcc overAcc = oversMap.computeIfAbsent(b.getOverNumber(), o -> new OverAcc(innings, o));
            overAcc.runs += b.getRuns();
            if (b.isWicket()) overAcc.wickets++;
            if (b.isLegal()) overAcc.legalBalls++;
            overAcc.pills.add(b.getShortCode());
        }

        List<BatterStat> batterStats = batters.values().stream()
                .map(a -> new BatterStat(a.name, a.runs, a.balls, a.fours, a.sixes,
                        computeStrikeRate(a.runs, a.balls), a.out, a.out ? a.dismissal : "not out"))
                .toList();

        List<BowlerStat> bowlerStats = bowlers.values().stream()
                .map(a -> new BowlerStat(a.name, a.legalBalls, formatOvers(a.legalBalls),
                        a.runs, a.wickets, a.wides, a.noBalls, computeEconomy(a.runs, a.legalBalls)))
                .toList();

        List<OverSummary> overSummaries = oversMap.values().stream()
                .map(o -> new OverSummary(o.innings, o.over, o.runs, o.wickets, o.legalBalls, List.copyOf(o.pills)))
                .toList();

        int extras = wides + noBalls + byes + legByes;
        return new InningsCard(
                innings, batTeam, bowlTeam, totalRuns, totalWickets, legalBalls,
                formatOvers(legalBalls), computeRunRate(totalRuns, legalBalls),
                extras, wides, noBalls, byes, legByes, fours, sixes,
                batterStats, bowlerStats, fow, overSummaries
        );
    }

    private static class BatterAcc {
        final String name;
        int runs, balls, fours, sixes;
        boolean out;
        String dismissal = "not out";
        BatterAcc(String name) { this.name = name; }
    }

    private static class BowlerAcc {
        final String name;
        int legalBalls, runs, wickets, wides, noBalls;
        BowlerAcc(String name) { this.name = name; }
    }

    private static class OverAcc {
        final int innings, over;
        int runs, wickets, legalBalls;
        final List<String> pills = new ArrayList<>();
        OverAcc(int innings, int over) { this.innings = innings; this.over = over; }
    }
}
