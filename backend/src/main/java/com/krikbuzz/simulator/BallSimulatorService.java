package com.krikbuzz.simulator;

import com.krikbuzz.ai.CommentaryService;
import com.krikbuzz.ai.InningsSummaryRepository;
import com.krikbuzz.ai.InningsSummaryService;
import com.krikbuzz.ball.Ball;
import com.krikbuzz.ball.BallDtos.BallDto;
import com.krikbuzz.ball.BallDtos.SimulateBallRequest;
import com.krikbuzz.ball.BallRepository;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.match.MatchService;
import com.krikbuzz.match.MatchStateDtos.MatchSummaryDto;
import com.krikbuzz.match.ScorecardCalculator;
import com.krikbuzz.prediction.PredictionRepository;
import com.krikbuzz.prediction.PredictionService;
import com.krikbuzz.push.PushService;
import com.krikbuzz.ws.MatchWebSocketHandler;
import com.krikbuzz.ws.WsMessageBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.*;

/**
 * Authoritative cricket delivery recorder and match state machine.
 * Generates realistic deliveries, enforces strict seq ordering, updates match state,
 * broadcasts immediately over WebSockets, then triggers async AI commentary, prediction
 * scoring, innings summary (G2), and wicket Web Push notifications.
 */
@Service
public class BallSimulatorService {

    private static final Logger log = LoggerFactory.getLogger(BallSimulatorService.class);

    private static final String[] WICKET_TYPES = {"caught", "bowled", "lbw", "caught", "stumped", "runout"};

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final PredictionRepository predictionRepository;
    private final InningsSummaryRepository summaryRepository;
    private final MatchService matchService;
    private final PredictionService predictionService;
    private final CommentaryService commentaryService;
    private final InningsSummaryService inningsSummaryService;
    private final PushService pushService;
    private final WsMessageBus wsMessageBus;

    private final Random random = new Random();

    public BallSimulatorService(MatchRepository matchRepository,
                                BallRepository ballRepository,
                                PredictionRepository predictionRepository,
                                InningsSummaryRepository summaryRepository,
                                MatchService matchService,
                                PredictionService predictionService,
                                CommentaryService commentaryService,
                                InningsSummaryService inningsSummaryService,
                                PushService pushService,
                                WsMessageBus wsMessageBus) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.predictionRepository = predictionRepository;
        this.summaryRepository = summaryRepository;
        this.matchService = matchService;
        this.predictionService = predictionService;
        this.commentaryService = commentaryService;
        this.inningsSummaryService = inningsSummaryService;
        this.pushService = pushService;
        this.wsMessageBus = wsMessageBus;
    }

    @Transactional
    public BallDto recordNextBall(String matchId, SimulateBallRequest manualReq) {
        if (manualReq != null && "reset".equalsIgnoreCase(manualReq.action())) {
            resetMatch(matchId);
            return null;
        }

        Match match = matchService.getMatchOrThrow(matchId);
        if ("COMPLETED".equals(match.getStatus())) {
            resetMatch(matchId);
            match = matchService.getMatchOrThrow(matchId);
        }

        List<Ball> allBalls = ballRepository.findByMatchIdOrderBySeqAsc(matchId);
        int innings = match.getCurrentInnings();
        List<Ball> innBalls = allBalls.stream().filter(b -> b.getInnings() == innings).toList();

        boolean isInn1 = innings == 1;
        String battingTeam = isInn1 ? match.getTeamA() : match.getTeamB();
        String bowlingTeam = isInn1 ? match.getTeamB() : match.getTeamA();
        List<String> batOrder = isInn1 ? CricketTeams.INDIA_BATTERS : CricketTeams.AUS_BATTERS;
        List<String> bowlOrder = isInn1 ? CricketTeams.AUS_BOWLERS : CricketTeams.INDIA_BOWLERS;

        // Reconstruct current crease & score deterministically from persisted deliveries
        CreaseState state = reconstructCrease(innBalls, batOrder, bowlOrder);

        // Determine delivery outcome (manual admin override or realistic T20 weighted draw)
        DeliveryOutcome outcome = (manualReq != null && hasOverride(manualReq))
                ? buildManualOutcome(manualReq, state.teamWickets)
                : generateWeightedOutcome(innings, state.legalBalls, match.getOversLimit() * 6, state.teamScore, state.teamWickets, match.getTargetRuns());

        int newSeq = match.getLastSeq() + 1;
        int overNumber = (state.legalBalls / 6) + 1;
        int legalAfter = outcome.legal ? state.legalBalls + 1 : state.legalBalls;
        int ballInOver = outcome.legal ? ((state.legalBalls % 6) + 1) : ((state.legalBalls % 6) + 1);
        int teamScoreAfter = state.teamScore + outcome.totalRuns;
        int teamWicketsAfter = state.teamWickets + (outcome.wicket ? 1 : 0);
        String oversText = ScorecardCalculator.formatOvers(legalAfter);
        double runRate = ScorecardCalculator.computeRunRate(teamScoreAfter, legalAfter);
        boolean overCompleted = outcome.legal && (legalAfter % 6 == 0);

        boolean maxOversReached = legalAfter >= (match.getOversLimit() * 6);
        boolean allOut = teamWicketsAfter >= 10;
        boolean chasedDown = innings == 2 && match.getTargetRuns() != null && teamScoreAfter >= match.getTargetRuns();
        boolean inningsCompleted = maxOversReached || allOut || chasedDown;
        boolean matchCompleted = innings == 2 && inningsCompleted;

        String shortCode = formatShortCode(outcome);

        Ball ball = new Ball();
        ball.setId(UUID.randomUUID().toString());
        ball.setMatchId(matchId);
        ball.setSeq(newSeq);
        ball.setInnings(innings);
        ball.setOverNumber(overNumber);
        ball.setBallInOver(ballInOver);
        ball.setBattingTeam(battingTeam);
        ball.setBowlingTeam(bowlingTeam);
        ball.setBatter(state.striker);
        ball.setNonStriker(state.nonStriker);
        ball.setBowler(state.bowler);
        ball.setRuns(outcome.totalRuns);
        ball.setBatRuns(outcome.batRuns);
        ball.setExtraRuns(outcome.extraRuns);
        ball.setExtraType(outcome.extraType);
        ball.setLegal(outcome.legal);
        ball.setWicket(outcome.wicket);
        ball.setWicketType(outcome.wicket ? outcome.wicketType : null);
        ball.setDismissedBatter(outcome.wicket ? state.striker : null);
        ball.setTeamScore(teamScoreAfter);
        ball.setTeamWickets(teamWicketsAfter);
        ball.setOversText(oversText);
        ball.setRunRate(runRate);
        ball.setOverCompleted(overCompleted);
        ball.setInningsCompleted(inningsCompleted);
        ball.setMatchCompleted(matchCompleted);
        ball.setShortCode(shortCode);
        ball.setCreatedAt(Instant.now());

        ballRepository.save(ball);

        // Update match pointer & transitions
        match.setLastSeq(newSeq);
        match.setUpdatedAt(Instant.now());
        if (inningsCompleted && innings == 1) {
            match.setTargetRuns(teamScoreAfter + 1);
            match.setCurrentInnings(2);
            match.setStatus("LIVE");
        } else if (matchCompleted) {
            match.setStatus("COMPLETED");
            if (chasedDown) {
                int wicketsLeft = Math.max(1, 10 - teamWicketsAfter);
                match.setResultText(match.getTeamB() + " won by " + wicketsLeft + " wicket(s)!");
            } else if (match.getTargetRuns() != null && teamScoreAfter == match.getTargetRuns() - 1) {
                match.setResultText("Match tied! What a thriller!");
            } else {
                int margin = match.getTargetRuns() != null ? (match.getTargetRuns() - 1 - teamScoreAfter) : 0;
                match.setResultText(match.getTeamA() + " won by " + margin + " run(s)!");
            }
        }
        matchRepository.save(match);

        // 1. Prepare live WS payload (<10ms — NEVER waits for Gemini!)
        List<Ball> updatedBalls = new ArrayList<>(allBalls);
        updatedBalls.add(ball);
        MatchSummaryDto summary = matchService.buildSummary(match, updatedBalls);
        Map<String, Object> ballPayload = MatchWebSocketHandler.toBallPayload(ball);
        ballPayload.put("scoreboard", summary);

        // 2. Score completed over predictions inside this transaction
        if (overCompleted || (inningsCompleted && !overCompleted)) {
            predictionService.scoreCompletedOver(matchId, innings, overNumber);
        }

        // 3. Dispatch WS fan-out + async AI commentary / summary / push AFTER DB commit
        //    so reconnecting clients & background workers always see the committed row!
        final boolean triggerSummary = inningsCompleted;
        final int completedInnings = innings;
        final Runnable afterCommitTasks = () -> {
            wsMessageBus.publish(matchId, "ball", ball.getSeq(), ballPayload);
            commentaryService.generateAndBroadcastAsync(ball);
            if (triggerSummary) {
                inningsSummaryService.generateAndBroadcastAsync(matchId, completedInnings);
            }
            if (ball.isWicket()) {
                pushService.notifyWicketAsync(ball);
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    afterCommitTasks.run();
                }
            });
        } else {
            afterCommitTasks.run();
        }

        return BallDto.from(ball);
    }

    @Transactional
    public void resetMatch(String matchId) {
        Match match = matchService.getMatchOrThrow(matchId);
        ballRepository.deleteByMatchId(matchId);
        // Preserve SCORED predictions so the live leaderboard never wipes points on match loops!
        // Only clear dangling unscored picks from the ended cycle.
        predictionRepository.deleteByMatchIdAndScoredFalse(matchId);
        summaryRepository.deleteByMatchId(matchId);

        match.setCurrentInnings(1);
        match.setLastSeq(0);
        match.setTargetRuns(null);
        match.setResultText(null);
        match.setStatus("LIVE");
        match.setCycleNumber(match.getCycleNumber() + 1);
        match.setUpdatedAt(Instant.now());
        matchRepository.save(match);

        MatchSummaryDto freshSummary = matchService.buildSummary(match, List.of());
        wsMessageBus.publish(matchId, "match_reset", 0, Map.of(
                "type", "match_reset",
                "matchId", matchId,
                "cycleNumber", match.getCycleNumber(),
                "scoreboard", freshSummary
        ));
        log.info("Reset match '{}' for live cycle #{} (leaderboard scores preserved)", matchId, match.getCycleNumber());
    }

    private CreaseState reconstructCrease(List<Ball> innBalls, List<String> batOrder, List<String> bowlOrder) {
        String striker = batOrder.get(0);
        String nonStriker = batOrder.get(1);
        int nextBatIdx = 2;
        int teamScore = 0;
        int teamWickets = 0;
        int legalBalls = 0;

        for (Ball b : innBalls) {
            teamScore += b.getRuns();
            if (b.isWicket()) {
                teamWickets++;
                String newBatter = nextBatIdx < batOrder.size() ? batOrder.get(nextBatIdx++) : batOrder.get(batOrder.size() - 1);
                if (b.getDismissedBatter() == null || b.getDismissedBatter().equals(striker)) {
                    striker = newBatter;
                } else {
                    nonStriker = newBatter;
                }
            } else if (b.getBatRuns() % 2 == 1 || (("bye".equals(b.getExtraType()) || "legbye".equals(b.getExtraType())) && b.getExtraRuns() % 2 == 1)) {
                String tmp = striker;
                striker = nonStriker;
                nonStriker = tmp;
            }

            if (b.isLegal()) {
                legalBalls++;
                if (legalBalls % 6 == 0) {
                    String tmp = striker;
                    striker = nonStriker;
                    nonStriker = tmp;
                }
            }
        }

        int currentOverIdx = legalBalls / 6;
        String bowler = bowlOrder.get(currentOverIdx % bowlOrder.size());
        return new CreaseState(striker, nonStriker, bowler, teamScore, teamWickets, legalBalls);
    }

    private boolean hasOverride(SimulateBallRequest req) {
        return req.runs() != null || Boolean.TRUE.equals(req.wicket())
                || (req.extraType() != null && !req.extraType().isBlank());
    }

    private DeliveryOutcome buildManualOutcome(SimulateBallRequest req, int currentWickets) {
        String extra = req.extraType() != null && !req.extraType().isBlank() ? req.extraType().trim().toLowerCase() : null;
        boolean wicket = Boolean.TRUE.equals(req.wicket()) && currentWickets < 10;
        int reqRuns = req.runs() != null ? Math.max(0, Math.min(6, req.runs())) : 0;

        if ("wide".equals(extra)) {
            int extraRuns = 1 + reqRuns;
            return new DeliveryOutcome(extraRuns, 0, extraRuns, "wide", false, false, null);
        }
        if ("noball".equals(extra)) {
            return new DeliveryOutcome(1 + reqRuns, reqRuns, 1, "noball", false, false, null);
        }
        if ("bye".equals(extra) || "legbye".equals(extra)) {
            int r = reqRuns > 0 ? reqRuns : 1;
            return new DeliveryOutcome(r, 0, r, extra, true, false, null);
        }
        String wt = wicket
                ? (req.wicketType() != null && !req.wicketType().isBlank() ? req.wicketType().toLowerCase() : "caught")
                : null;
        return new DeliveryOutcome(wicket ? 0 : reqRuns, wicket ? 0 : reqRuns, 0, null, true, wicket, wt);
    }

    private DeliveryOutcome generateWeightedOutcome(int innings, int legalBalls, int maxBalls,
                                                    int score, int wickets, Integer target) {
        int roll = random.nextInt(100);
        boolean deathPhase = legalBalls >= maxBalls - 12;

        if (roll < 5) {
            // Wide
            return new DeliveryOutcome(1, 0, 1, "wide", false, false, null);
        } else if (roll < 7) {
            // No-ball with exciting bonus chance
            int bat = random.nextInt(10) < 3 ? 4 : 1;
            return new DeliveryOutcome(1 + bat, bat, 1, "noball", false, false, null);
        } else if (roll < 9) {
            return new DeliveryOutcome(1, 0, 1, "legbye", true, false, null);
        } else if (roll < (wickets >= 7 ? 15 : 17)) {
            // Wicket! (~8% per ball for exciting highlights)
            String wt = WICKET_TYPES[random.nextInt(WICKET_TYPES.length)];
            return new DeliveryOutcome(0, 0, 0, null, true, true, wt);
        } else if (roll < (deathPhase ? 29 : 36)) {
            return new DeliveryOutcome(0, 0, 0, null, true, false, null);
        } else if (roll < 64) {
            return new DeliveryOutcome(1, 1, 0, null, true, false, null);
        } else if (roll < 77) {
            return new DeliveryOutcome(2, 2, 0, null, true, false, null);
        } else if (roll < 80) {
            return new DeliveryOutcome(3, 3, 0, null, true, false, null);
        } else if (roll < 92) {
            return new DeliveryOutcome(4, 4, 0, null, true, false, null);
        } else {
            return new DeliveryOutcome(6, 6, 0, null, true, false, null);
        }
    }

    private String formatShortCode(DeliveryOutcome o) {
        if (o.wicket) return "W";
        if ("wide".equals(o.extraType)) return o.totalRuns > 1 ? o.totalRuns + "WD" : "WD";
        if ("noball".equals(o.extraType)) return o.batRuns > 0 ? o.batRuns + "NB" : "NB";
        if ("bye".equals(o.extraType)) return o.totalRuns + "B";
        if ("legbye".equals(o.extraType)) return o.totalRuns + "LB";
        return String.valueOf(o.batRuns);
    }

    private record CreaseState(String striker, String nonStriker, String bowler,
                               int teamScore, int teamWickets, int legalBalls) {}

    private record DeliveryOutcome(int totalRuns, int batRuns, int extraRuns, String extraType,
                                   boolean legal, boolean wicket, String wicketType) {}
}
