package com.krikbuzz.ai;

import com.krikbuzz.ai.AiDtos.AskResponse;
import com.krikbuzz.ai.MatchFactsBuilder.MatchFacts;
import com.krikbuzz.ball.Ball;
import com.krikbuzz.ball.BallRepository;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchService;
import com.krikbuzz.match.ScorecardCalculator.BatterStat;
import com.krikbuzz.match.ScorecardCalculator.BowlerStat;
import com.krikbuzz.match.ScorecardCalculator.InningsCard;
import com.krikbuzz.match.ScorecardCalculator.OverSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Grounded "Ask the Match" Q&A service (M6b).
 *
 * Anti-hallucination guarantees:
 * 1. Explicit code-level refusal for out-of-scope questions (weather, betting, personal info, external matches).
 * 2. Exact statistics computed directly from PostgreSQL match_balls rows via MatchFactsBuilder.
 * 3. When Gemini is enabled, feeds ONLY MatchFacts JSON + runs NumericFactVerifier on the reply.
 *    If ANY invented number appears, Gemini's reply is rejected and replaced with the verified DB answer.
 */
@Service
public class AskMatchService {

    private static final List<Pattern> OUT_OF_SCOPE_PATTERNS = List.of(
            Pattern.compile("(?i)\\b(weather|rain|temperature|forecast|humidity|wind\\s+speed)\\b"),
            Pattern.compile("(?i)\\b(tomorrow|next\\s+week|yesterday|schedule|ticket|price|auction|salary|net\\s*worth|wife|girlfriend|age|birthday|height|born|career|history|world\\s+cup\\s+20\\d\\d|ipl\\s+20\\d\\d)\\b"),
            Pattern.compile("(?i)\\b(bet|betting|odds|dream11|fantasy\\s+pick|gamble|stock|crypto|bitcoin|president|prime\\s+minister|recipe|code|java|python|capital\\s+of)\\b"),
            Pattern.compile("(?i)\\b(who\\s+will\\s+win|predict\\s+the\\s+winner|guarantee|sure\\s+winner)\\b")
    );

    private final MatchService matchService;
    private final BallRepository ballRepository;
    private final GeminiClient geminiClient;

    public AskMatchService(MatchService matchService,
                           BallRepository ballRepository,
                           GeminiClient geminiClient) {
        this.matchService = matchService;
        this.ballRepository = ballRepository;
        this.geminiClient = geminiClient;
    }

    @Transactional(readOnly = true)
    public AskResponse ask(String matchId, String rawQuestion) {
        Match match = matchService.getMatchOrThrow(matchId);
        String question = rawQuestion.trim();
        String lower = question.toLowerCase();

        // Guardrail 1: Refuse out-of-scope questions before calling any LLM
        for (Pattern p : OUT_OF_SCOPE_PATTERNS) {
            if (p.matcher(lower).find()) {
                return new AskResponse(
                        "I can only answer questions using the stored ball-by-ball data for this match — I cannot answer about weather, outside stats, personal info, betting odds, or predictions.",
                        true,
                        true,
                        "guardrail-refusal",
                        0,
                        List.of("Out-of-scope question blocked by code-level guardrail")
                );
            }
        }

        List<Ball> balls = ballRepository.findByMatchIdOrderBySeqAsc(matchId);
        if (balls.isEmpty()) {
            return new AskResponse(
                    "No deliveries have been bowled yet in " + match.getTitle() + ", so there is no match data to answer from yet.",
                    true,
                    true,
                    "grounded-engine",
                    0,
                    List.of("0 balls recorded in database")
            );
        }

        MatchFacts facts = MatchFactsBuilder.build(match, balls);

        // Guardrail 2: Try Gemini ONLY if configured, strictly grounded + numeric post-verification
        if (geminiClient.isConfigured()) {
            String factsText = MatchFactsBuilder.toCompactJsonSummary(facts);
            String prompt = """
                    You are Krikbuzz Live's factual match analyst.
                    RULES (STRICT):
                    1. Answer ONLY using the exact match data below.
                    2. NEVER invent, estimate, or round any statistic not shown below.
                    3. If the question cannot be answered from the data below, reply starting with "REFUSED:" and explain briefly why.
                    4. Keep your answer concise (1-2 sentences).

                    MATCH DATA:
                    %s

                    USER QUESTION: %s
                    """.formatted(factsText, question);

            Optional<String> llmReply = geminiClient.generateText(prompt);
            if (llmReply.isPresent()) {
                String answer = llmReply.get().trim();
                if (answer.toUpperCase().startsWith("REFUSED:")) {
                    return new AskResponse(
                            answer.substring(8).trim(),
                            true,
                            true,
                            "gemini-refusal",
                            0,
                            List.of("Question not answerable from stored match data")
                    );
                }
                var check = NumericFactVerifier.verify(answer, facts.allowedNumbers());
                if (check.verified()) {
                    return new AskResponse(
                            answer,
                            true,
                            false,
                            "gemini-verified",
                            check.checkedCount(),
                            List.of("Verified against " + balls.size() + " stored deliveries (" + check.checkedCount() + " numbers checked)")
                    );
                }
                // If Gemini hallucinated even ONE number, fall through to deterministic DB engine!
            }
        }

        // Guardrail 3: Deterministic DB-computed grounded answer engine
        return answerFromFacts(question, lower, facts);
    }

    public static AskResponse answerFromFacts(String question, String lower, MatchFacts f) {
        String cite = "Derived from " + f.allBalls().size() + " stored deliveries (seq 1–" + f.match().getLastSeq() + ")";

        // Check specific player mention first
        for (BatterStat b : collectBatters(f)) {
            if (matchesName(lower, b.name())) {
                BowlerStat asBowler = collectBowlers(f).stream()
                        .filter(bw -> bw.name().equalsIgnoreCase(b.name())).findFirst().orElse(null);
                if (asBowler != null && asBowler.legalBalls() > 0 && lower.contains("bowl") || (asBowler != null && lower.contains("wicket"))) {
                    String ans = b.name() + " has bowling figures of " + asBowler.wickets() + "/" + asBowler.runsConceded()
                            + " in " + asBowler.overs() + " overs (economy " + asBowler.economy() + ").";
                    return ok(ans, cite, f);
                }
                String ans = b.name() + " has scored " + b.runs() + " runs off " + b.balls()
                        + " balls (" + b.fours() + " fours, " + b.sixes() + " sixes, SR " + b.strikeRate()
                        + ", " + b.dismissal() + ").";
                return ok(ans, cite, f);
            }
        }
        for (BowlerStat bw : collectBowlers(f)) {
            if (matchesName(lower, bw.name())) {
                String ans = bw.name() + " has bowled " + bw.overs() + " overs, conceding "
                        + bw.runsConceded() + " runs for " + bw.wickets() + " wicket(s) (economy " + bw.economy() + ").";
                return ok(ans, cite, f);
            }
        }

        // Top scorer / most runs
        if (lower.contains("top scorer") || lower.contains("highest scorer") || lower.contains("most runs")
                || lower.contains("leading scorer") || lower.contains("best batter") || lower.contains("best batsman")) {
            if (f.topScorer() == null) {
                return refuse("No batting runs have been recorded yet in this match.");
            }
            BatterStat ts = f.topScorer();
            String ans = "The top scorer so far is " + ts.name() + " with " + ts.runs()
                    + " run" + (ts.runs() == 1 ? "" : "s") + " off " + ts.balls()
                    + " ball" + (ts.balls() == 1 ? "" : "s") + " (" + ts.fours()
                    + " four" + (ts.fours() == 1 ? "" : "s") + ", " + ts.sixes()
                    + " six" + (ts.sixes() == 1 ? "" : "es") + ", SR " + ts.strikeRate() + ").";
            return ok(ans, cite, f);
        }

        // Top bowler / most wickets
        if (lower.contains("wicket taker") || lower.contains("most wickets") || lower.contains("top bowler")
                || lower.contains("best bowler") || lower.contains("leading bowler")) {
            if (f.topBowler() == null || f.topBowler().wickets() == 0) {
                return ok("No wickets have fallen yet in the stored deliveries — the best bowling figures so far belong to "
                        + (f.topBowler() != null ? f.topBowler().name() + " (0/" + f.topBowler().runsConceded() + " in " + f.topBowler().overs() + " overs)." : "nobody yet."),
                        cite, f);
            }
            BowlerStat tb = f.topBowler();
            String ans = "The leading wicket-taker is " + tb.name() + " with " + tb.wickets()
                    + "/" + tb.runsConceded() + " in " + tb.overs() + " overs (economy " + tb.economy() + ").";
            return ok(ans, cite, f);
        }

        // Highest / biggest / best over
        if (lower.contains("highest over") || lower.contains("biggest over") || lower.contains("most expensive over")
                || lower.contains("best over")) {
            OverSummary ho = f.highestOver();
            if (ho == null) {
                return refuse("No completed or active overs exist yet in the match data.");
            }
            String ans = "The highest-scoring over so far is Innings " + ho.innings() + ", Over " + ho.over()
                    + " with " + ho.runs() + " runs and " + ho.wickets() + " wicket(s).";
            return ok(ans, cite, f);
        }

        // Sixes / fours / boundaries / extras
        if (lower.contains("six") || lower.contains("6s")) {
            return ok("There have been " + f.totalSixes() + " six(es) in the match so far ("
                    + f.innings1().sixes() + " in innings 1"
                    + (f.innings2() != null ? ", " + f.innings2().sixes() + " in innings 2)." : ")."), cite, f);
        }
        if (lower.contains("four") || lower.contains("4s") || lower.contains("boundar")) {
            int totalBoundaries = f.totalFours() + f.totalSixes();
            return ok("So far there have been " + f.totalFours() + " fours and " + f.totalSixes()
                    + " sixes (" + totalBoundaries + " total boundaries).", cite, f);
        }
        if (lower.contains("extra") || lower.contains("wide") || lower.contains("no ball") || lower.contains("noball")) {
            return ok("Total extras so far: " + f.totalExtras() + " (" + f.totalWides() + " wides, "
                    + f.totalNoBalls() + " no-balls).", cite, f);
        }

        // Target / required run rate / need
        if (lower.contains("target") || lower.contains("required") || lower.contains("rrr") || lower.contains("need")) {
            if (f.match().getTargetRuns() == null) {
                return ok("This is still the 1st innings (" + f.currentCard().battingTeam() + " "
                        + f.currentCard().runs() + "/" + f.currentCard().wickets() + " in " + f.currentCard().overs()
                        + " overs), so no chase target has been set yet.", cite, f);
            }
            int needed = Math.max(0, f.match().getTargetRuns() - f.currentCard().runs());
            int ballsLeft = Math.max(0, f.match().getOversLimit() * 6 - f.currentCard().legalBalls());
            String ans = "The target is " + f.match().getTargetRuns() + ". " + f.currentCard().battingTeam()
                    + " needs " + needed + " more runs from " + ballsLeft + " legal balls.";
            return ok(ans, cite, f);
        }

        // Current score / run rate / status / summary
        if (lower.contains("score") || lower.contains("run rate") || lower.contains("crr") || lower.contains("overs")
                || lower.contains("status") || lower.contains("happening") || lower.contains("match")) {
            InningsCard c = f.currentCard();
            String ans = c.battingTeam() + " is at " + c.runs() + "/" + c.wickets() + " in " + c.overs()
                    + " overs (CRR " + c.runRate() + ")."
                    + (f.match().getResultText() != null ? " " + f.match().getResultText() : "");
            return ok(ans, cite, f);
        }

        // Last ball / recent balls / who is batting / bowling
        if (lower.contains("last") || lower.contains("recent") || lower.contains("batting") || lower.contains("bowling")
                || lower.contains("crease") || lower.contains("striker")) {
            Ball last = f.allBalls().get(f.allBalls().size() - 1);
            String ans = "Last delivery (seq " + last.getSeq() + ", " + last.getOversText() + "): "
                    + last.getBowler() + " to " + last.getBatter() + " — " + last.getShortCode()
                    + ". On strike: " + last.getBatter() + " & " + last.getNonStriker() + ".";
            return ok(ans, cite, f);
        }

        // Venue / toss
        if (lower.contains("venue") || lower.contains("stadium") || lower.contains("where")) {
            return ok("This match is being played at " + f.match().getVenue() + ".", cite, f);
        }
        if (lower.contains("toss")) {
            return ok("Toss update: " + f.match().getToss() + ".", cite, f);
        }

        // Total wickets fallen
        if (lower.contains("wicket")) {
            int totalW = f.innings1().wickets() + (f.innings2() != null ? f.innings2().wickets() : 0);
            return ok("A total of " + totalW + " wicket(s) have fallen so far ("
                    + f.innings1().wickets() + " in innings 1"
                    + (f.innings2() != null ? ", " + f.innings2().wickets() + " in innings 2)." : ")."), cite, f);
        }

        // Honest refusal when question doesn't match verifiable stored facts
        return refuse("The stored match data cannot reliably answer \"" + question + "\". Try asking about the top scorer, top bowler, current score, run rate, sixes, extras, highest over, target, toss, or a player's stats.");
    }

    private static AskResponse ok(String answer, String citation, MatchFacts facts) {
        int numCount = NumericFactVerifier.extractNumbers(answer).size();
        return new AskResponse(answer, true, false, "grounded-engine", numCount, List.of(citation));
    }

    private static AskResponse refuse(String reason) {
        return new AskResponse(reason, true, true, "guardrail-refusal", 0, List.of("Insufficient data in stored match records"));
    }

    private static List<BatterStat> collectBatters(MatchFacts f) {
        List<BatterStat> all = new ArrayList<>(f.innings1().batters());
        if (f.innings2() != null) all.addAll(f.innings2().batters());
        return all;
    }

    private static List<BowlerStat> collectBowlers(MatchFacts f) {
        List<BowlerStat> all = new ArrayList<>(f.innings1().bowlers());
        if (f.innings2() != null) all.addAll(f.innings2().bowlers());
        return all;
    }

    private static boolean matchesName(String lowerQuestion, String fullName) {
        String lowerFull = fullName.toLowerCase();
        if (lowerQuestion.contains(lowerFull)) return true;
        String[] parts = lowerFull.split("\\s+");
        for (String p : parts) {
            if (p.length() >= 4 && lowerQuestion.contains(p)) {
                return true;
            }
        }
        return false;
    }
}
