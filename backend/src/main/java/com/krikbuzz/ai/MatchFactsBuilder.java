package com.krikbuzz.ai;

import com.krikbuzz.ball.Ball;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.ScorecardCalculator;
import com.krikbuzz.match.ScorecardCalculator.*;

import java.util.*;

/**
 * Computes exact, verified MatchFacts directly from persisted database rows.
 * Also builds the allowed-number set used by NumericFactVerifier.
 */
public final class MatchFactsBuilder {

    private MatchFactsBuilder() {}

    public record MatchFacts(
            Match match,
            List<Ball> allBalls,
            InningsCard innings1,
            InningsCard innings2,
            InningsCard currentCard,
            BatterStat topScorer,
            BowlerStat topBowler,
            OverSummary highestOver,
            int totalFours,
            int totalSixes,
            int totalExtras,
            int totalWides,
            int totalNoBalls,
            Set<String> allowedNumbers
    ) {}

    public static MatchFacts build(Match match, List<Ball> allBalls) {
        InningsCard inn1 = ScorecardCalculator.buildInningsCard(1, match.getTeamA(), match.getTeamB(), allBalls);
        boolean hasInn2 = match.getCurrentInnings() >= 2 || allBalls.stream().anyMatch(b -> b.getInnings() == 2);
        InningsCard inn2 = hasInn2
                ? ScorecardCalculator.buildInningsCard(2, match.getTeamB(), match.getTeamA(), allBalls)
                : null;
        InningsCard current = (match.getCurrentInnings() == 2 && inn2 != null) ? inn2 : inn1;

        List<BatterStat> allBatters = new ArrayList<>(inn1.batters());
        List<BowlerStat> allBowlers = new ArrayList<>(inn1.bowlers());
        List<OverSummary> allOvers = new ArrayList<>(inn1.oversList());
        if (inn2 != null) {
            allBatters.addAll(inn2.batters());
            allBowlers.addAll(inn2.bowlers());
            allOvers.addAll(inn2.oversList());
        }

        BatterStat topScorer = allBatters.stream()
                .max(Comparator.comparingInt(BatterStat::runs).thenComparing(Comparator.comparingInt(BatterStat::balls).reversed()))
                .filter(b -> b.runs() > 0 || b.balls() > 0)
                .orElse(null);

        BowlerStat topBowler = allBowlers.stream()
                .max(Comparator.comparingInt(BowlerStat::wickets)
                        .thenComparing(Comparator.comparingInt(BowlerStat::runsConceded).reversed()))
                .filter(b -> b.legalBalls() > 0 || b.wickets() > 0)
                .orElse(null);

        OverSummary highestOver = allOvers.stream()
                .max(Comparator.comparingInt(OverSummary::runs))
                .orElse(null);

        int totalFours = inn1.fours() + (inn2 != null ? inn2.fours() : 0);
        int totalSixes = inn1.sixes() + (inn2 != null ? inn2.sixes() : 0);
        int totalExtras = inn1.extras() + (inn2 != null ? inn2.extras() : 0);
        int totalWides = inn1.wides() + (inn2 != null ? inn2.wides() : 0);
        int totalNoBalls = inn1.noBalls() + (inn2 != null ? inn2.noBalls() : 0);

        Set<String> allowed = new HashSet<>();
        // Standard small structural constants
        allowed.add("1");
        allowed.add("2");
        allowed.add("3");
        allowed.add("4");
        allowed.add("5");
        allowed.add("6");
        allowed.add("0");
        allowed.add(String.valueOf(match.getOversLimit()));
        allowed.add(String.valueOf(match.getCurrentInnings()));
        allowed.add(String.valueOf(match.getLastSeq()));
        if (match.getTargetRuns() != null) {
            allowed.add(String.valueOf(match.getTargetRuns()));
            int runsNeeded = Math.max(0, match.getTargetRuns() - current.runs());
            int ballsLeft = Math.max(0, match.getOversLimit() * 6 - current.legalBalls());
            allowed.add(String.valueOf(runsNeeded));
            allowed.add(String.valueOf(ballsLeft));
            if (ballsLeft > 0) {
                allowed.add(String.valueOf(ScorecardCalculator.round2((runsNeeded * 6.0) / ballsLeft)));
            }
        }
        allowed.add(String.valueOf(totalFours));
        allowed.add(String.valueOf(totalSixes));
        allowed.add(String.valueOf(totalExtras));
        allowed.add(String.valueOf(totalWides));
        allowed.add(String.valueOf(totalNoBalls));
        allowed.add(String.valueOf(allBalls.size()));

        addCardNumbers(allowed, inn1);
        if (inn2 != null) {
            addCardNumbers(allowed, inn2);
        }
        for (Ball b : allBalls) {
            allowed.add(String.valueOf(b.getSeq()));
            allowed.add(String.valueOf(b.getRuns()));
            allowed.add(String.valueOf(b.getOverNumber()));
            allowed.add(String.valueOf(b.getTeamScore()));
            allowed.add(String.valueOf(b.getTeamWickets()));
            allowed.add(b.getOversText());
            allowed.add(String.valueOf(b.getRunRate()));
        }

        return new MatchFacts(match, allBalls, inn1, inn2, current,
                topScorer, topBowler, highestOver,
                totalFours, totalSixes, totalExtras, totalWides, totalNoBalls, allowed);
    }

    private static void addCardNumbers(Set<String> allowed, InningsCard card) {
        allowed.add(String.valueOf(card.runs()));
        allowed.add(String.valueOf(card.wickets()));
        allowed.add(String.valueOf(card.legalBalls()));
        allowed.add(card.overs());
        allowed.add(String.valueOf(card.runRate()));
        allowed.add(String.valueOf(card.extras()));
        allowed.add(String.valueOf(card.wides()));
        allowed.add(String.valueOf(card.noBalls()));
        allowed.add(String.valueOf(card.byes()));
        allowed.add(String.valueOf(card.legByes()));
        allowed.add(String.valueOf(card.fours()));
        allowed.add(String.valueOf(card.sixes()));
        for (BatterStat b : card.batters()) {
            allowed.add(String.valueOf(b.runs()));
            allowed.add(String.valueOf(b.balls()));
            allowed.add(String.valueOf(b.fours()));
            allowed.add(String.valueOf(b.sixes()));
            allowed.add(String.valueOf(b.strikeRate()));
            allowed.add(String.valueOf((int) Math.round(b.strikeRate())));
        }
        for (BowlerStat bw : card.bowlers()) {
            allowed.add(String.valueOf(bw.legalBalls()));
            allowed.add(bw.overs());
            allowed.add(String.valueOf(bw.runsConceded()));
            allowed.add(String.valueOf(bw.wickets()));
            allowed.add(String.valueOf(bw.wides()));
            allowed.add(String.valueOf(bw.noBalls()));
            allowed.add(String.valueOf(bw.economy()));
        }
        for (OverSummary o : card.oversList()) {
            allowed.add(String.valueOf(o.over()));
            allowed.add(String.valueOf(o.runs()));
            allowed.add(String.valueOf(o.wickets()));
            allowed.add(String.valueOf(o.legalBalls()));
        }
        for (FallOfWicket f : card.fallOfWickets()) {
            allowed.add(String.valueOf(f.wicketNumber()));
            allowed.add(String.valueOf(f.score()));
            allowed.add(f.overs());
        }
    }

    public static String toCompactJsonSummary(MatchFacts f) {
        StringBuilder sb = new StringBuilder();
        sb.append("Match: ").append(f.match().getTitle())
                .append(" | Venue: ").append(f.match().getVenue())
                .append(" | Toss: ").append(f.match().getToss())
                .append(" | Status: ").append(f.match().getStatus())
                .append(" | Overs limit: ").append(f.match().getOversLimit()).append("\n");
        appendInnings(sb, f.innings1());
        if (f.innings2() != null) {
            sb.append("Target: ").append(f.match().getTargetRuns()).append("\n");
            appendInnings(sb, f.innings2());
        }
        if (f.match().getResultText() != null) {
            sb.append("Result: ").append(f.match().getResultText()).append("\n");
        }
        if (f.topScorer() != null) {
            sb.append("Top scorer: ").append(f.topScorer().name()).append(" ").append(f.topScorer().runs())
                    .append(" (").append(f.topScorer().balls()).append(" balls, SR ")
                    .append(f.topScorer().strikeRate()).append(")\n");
        }
        if (f.topBowler() != null) {
            sb.append("Top bowler: ").append(f.topBowler().name()).append(" ").append(f.topBowler().wickets())
                    .append("/").append(f.topBowler().runsConceded()).append(" in ").append(f.topBowler().overs())
                    .append(" ov (econ ").append(f.topBowler().economy()).append(")\n");
        }
        if (f.highestOver() != null) {
            sb.append("Highest over: Innings ").append(f.highestOver().innings())
                    .append(" Over ").append(f.highestOver().over())
                    .append(" = ").append(f.highestOver().runs()).append(" runs\n");
        }
        sb.append("Totals: fours=").append(f.totalFours())
                .append(", sixes=").append(f.totalSixes())
                .append(", extras=").append(f.totalExtras())
                .append(", balls=").append(f.allBalls().size()).append("\n");
        int start = Math.max(0, f.allBalls().size() - 6);
        if (!f.allBalls().isEmpty()) {
            sb.append("Last deliveries: ");
            for (int i = start; i < f.allBalls().size(); i++) {
                Ball b = f.allBalls().get(i);
                sb.append("#").append(b.getSeq()).append(" ").append(b.getOversText()).append(" ")
                        .append(b.getBowler()).append(" to ").append(b.getBatter()).append(": ").append(b.getShortCode());
                if (i < f.allBalls().size() - 1) sb.append("; ");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private static void appendInnings(StringBuilder sb, InningsCard c) {
        sb.append("Innings ").append(c.innings()).append(" (").append(c.battingTeam()).append("): ")
                .append(c.runs()).append("/").append(c.wickets()).append(" in ").append(c.overs())
                .append(" ov (CRR ").append(c.runRate()).append(", extras ").append(c.extras())
                .append(", 4s=").append(c.fours()).append(", 6s=").append(c.sixes()).append(")\n");
        if (!c.batters().isEmpty()) {
            sb.append("  Batting: ");
            for (int i = 0; i < c.batters().size(); i++) {
                BatterStat b = c.batters().get(i);
                sb.append(b.name()).append(" ").append(b.runs()).append("(").append(b.balls())
                        .append("b, 4s=").append(b.fours()).append(", 6s=").append(b.sixes())
                        .append(", SR ").append(b.strikeRate()).append(", ").append(b.dismissal()).append(")");
                if (i < c.batters().size() - 1) sb.append("; ");
            }
            sb.append("\n");
        }
        if (!c.bowlers().isEmpty()) {
            sb.append("  Bowling: ");
            for (int i = 0; i < c.bowlers().size(); i++) {
                BowlerStat bw = c.bowlers().get(i);
                sb.append(bw.name()).append(" ").append(bw.wickets()).append("/").append(bw.runsConceded())
                        .append(" (").append(bw.overs()).append(" ov, econ ").append(bw.economy()).append(")");
                if (i < c.bowlers().size() - 1) sb.append("; ");
            }
            sb.append("\n");
        }
        if (!c.fallOfWickets().isEmpty()) {
            sb.append("  Fall of wickets: ");
            for (int i = 0; i < c.fallOfWickets().size(); i++) {
                FallOfWicket f = c.fallOfWickets().get(i);
                sb.append(f.wicketNumber()).append("-").append(f.score()).append(" (")
                        .append(f.batter()).append(", ").append(f.overs()).append(" ov)");
                if (i < c.fallOfWickets().size() - 1) sb.append(", ");
            }
            sb.append("\n");
        }
    }
}
