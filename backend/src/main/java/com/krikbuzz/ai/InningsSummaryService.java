package com.krikbuzz.ai;

import com.krikbuzz.ai.AiDtos.InningsSummaryDto;
import com.krikbuzz.ball.Ball;
import com.krikbuzz.ball.BallRepository;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchService;
import com.krikbuzz.match.ScorecardCalculator;
import com.krikbuzz.match.ScorecardCalculator.BatterStat;
import com.krikbuzz.match.ScorecardCalculator.BowlerStat;
import com.krikbuzz.match.ScorecardCalculator.InningsCard;
import com.krikbuzz.match.ScorecardCalculator.OverSummary;
import com.krikbuzz.ws.WsMessageBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * G2: Generates an AI innings summary with 3 grounded highlights when an innings ends.
 */
@Service
public class InningsSummaryService {

    private static final Logger log = LoggerFactory.getLogger(InningsSummaryService.class);

    private final InningsSummaryRepository summaryRepository;
    private final BallRepository ballRepository;
    private final MatchService matchService;
    private final GeminiClient geminiClient;
    private final WsMessageBus wsMessageBus;

    public InningsSummaryService(InningsSummaryRepository summaryRepository,
                                 BallRepository ballRepository,
                                 MatchService matchService,
                                 GeminiClient geminiClient,
                                 WsMessageBus wsMessageBus) {
        this.summaryRepository = summaryRepository;
        this.ballRepository = ballRepository;
        this.matchService = matchService;
        this.geminiClient = geminiClient;
        this.wsMessageBus = wsMessageBus;
    }

    @Transactional(readOnly = true)
    public List<InningsSummaryDto> getSummaries(String matchId) {
        matchService.getMatchOrThrow(matchId);
        return summaryRepository.findByMatchIdOrderByInningsAsc(matchId)
                .stream().map(InningsSummaryDto::from).toList();
    }

    @Async("aiExecutor")
    public void generateAndBroadcastAsync(String matchId, int innings) {
        try {
            if (summaryRepository.findByMatchIdAndInnings(matchId, innings).isPresent()) {
                return;
            }
            Match match = matchService.getMatchOrThrow(matchId);
            List<Ball> innBalls = ballRepository.findByMatchIdAndInningsOrderBySeqAsc(matchId, innings);
            if (innBalls.isEmpty()) {
                return;
            }
            String defBat = innings == 1 ? match.getTeamA() : match.getTeamB();
            String defBowl = innings == 1 ? match.getTeamB() : match.getTeamA();
            InningsCard card = ScorecardCalculator.buildInningsCard(innings, defBat, defBowl, innBalls);

            List<String> highlights = buildDeterministicHighlights(card);
            String summaryText = card.battingTeam() + " finished innings " + innings + " at "
                    + card.runs() + "/" + card.wickets() + " in " + card.overs()
                    + " overs (run rate " + card.runRate() + ").";
            String source = "grounded-fallback";

            if (geminiClient.isConfigured()) {
                String prompt = """
                        Summarize this completed cricket innings in 1 crisp sentence (max 28 words) using ONLY the facts below.
                        Do NOT invent any number or record.
                        Facts: Team %s, Innings %d, Score %d/%d in %s overs, RR %.2f, Fours %d, Sixes %d, Extras %d.
                        Highlights: %s
                        """.formatted(card.battingTeam(), innings, card.runs(), card.wickets(), card.overs(),
                        card.runRate(), card.fours(), card.sixes(), card.extras(), String.join(" | ", highlights));
                Optional<String> raw = geminiClient.generateText(prompt);
                if (raw.isPresent()) {
                    String candidate = raw.get().replaceAll("\\s+", " ").trim();
                    Set<String> allowed = Set.of(
                            String.valueOf(innings), String.valueOf(card.runs()), String.valueOf(card.wickets()),
                            card.overs(), String.valueOf(card.runRate()), String.valueOf(card.fours()),
                            String.valueOf(card.sixes()), String.valueOf(card.extras()),
                            "1", "2", "3", "4", "6", "0"
                    );
                    if (NumericFactVerifier.verify(candidate, allowed).verified()) {
                        summaryText = candidate;
                        source = "gemini";
                    }
                }
            }

            InningsSummary saved = saveSummary(matchId, innings, card, summaryText, highlights, source);
            InningsSummaryDto dto = InningsSummaryDto.from(saved);

            wsMessageBus.publish(matchId, "innings_summary", null, Map.of(
                    "type", "innings_summary",
                    "matchId", matchId,
                    "summary", dto
            ));
        } catch (Exception ex) {
            log.warn("Failed to generate innings summary match={} inn={}: {}", matchId, innings, ex.getMessage());
        }
    }

    @Transactional
    protected InningsSummary saveSummary(String matchId, int innings, InningsCard card,
                                         String summaryText, List<String> highlights, String source) {
        return summaryRepository.findByMatchIdAndInnings(matchId, innings)
                .orElseGet(() -> summaryRepository.save(new InningsSummary(
                        matchId, innings, card.battingTeam(), card.runs(), card.wickets(),
                        card.overs(), card.runRate(), summaryText,
                        String.join("||", highlights), source
                )));
    }

    private List<String> buildDeterministicHighlights(InningsCard card) {
        List<String> list = new ArrayList<>();

        BatterStat topBat = card.batters().stream()
                .max(Comparator.comparingInt(BatterStat::runs))
                .orElse(null);
        if (topBat != null) {
            list.add("Top bat: " + topBat.name() + " scored " + topBat.runs() + " (" + topBat.balls()
                    + " balls, " + topBat.fours() + "x4, " + topBat.sixes() + "x6, SR " + topBat.strikeRate() + ").");
        } else {
            list.add("Team total: " + card.runs() + "/" + card.wickets() + " in " + card.overs() + " overs.");
        }

        BowlerStat topBowl = card.bowlers().stream()
                .max(Comparator.comparingInt(BowlerStat::wickets)
                        .thenComparing(Comparator.comparingInt(BowlerStat::runsConceded).reversed()))
                .orElse(null);
        if (topBowl != null) {
            list.add("Pick of bowlers: " + topBowl.name() + " took " + topBowl.wickets() + "/"
                    + topBowl.runsConceded() + " in " + topBowl.overs() + " overs (econ " + topBowl.economy() + ").");
        } else {
            list.add("Bowling extras conceded: " + card.extras() + " runs.");
        }

        OverSummary peakOver = card.oversList().stream()
                .max(Comparator.comparingInt(OverSummary::runs))
                .orElse(null);
        if (peakOver != null) {
            list.add("Turning point: Over " + peakOver.over() + " yielded " + peakOver.runs()
                    + " runs (" + card.fours() + " fours, " + card.sixes() + " sixes in the innings).");
        } else {
            list.add("Boundary count: " + card.fours() + " fours and " + card.sixes() + " sixes.");
        }
        return list;
    }
}
