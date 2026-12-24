package com.krikbuzz.prediction;

import com.krikbuzz.auth.UserPrincipal;
import com.krikbuzz.ball.Ball;
import com.krikbuzz.ball.BallRepository;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchService;
import com.krikbuzz.prediction.PredictionDtos.*;
import com.krikbuzz.ws.WsMessageBus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class PredictionService {

    private final PredictionRepository predictionRepository;
    private final BallRepository ballRepository;
    private final MatchService matchService;
    private final WsMessageBus wsMessageBus;

    public PredictionService(PredictionRepository predictionRepository,
                             BallRepository ballRepository,
                             MatchService matchService,
                             WsMessageBus wsMessageBus) {
        this.predictionRepository = predictionRepository;
        this.ballRepository = ballRepository;
        this.matchService = matchService;
        this.wsMessageBus = wsMessageBus;
    }

    @Transactional
    public PredictionDto placePrediction(String matchId, UserPrincipal user, CreatePredictionRequest req) {
        Match match = matchService.getMatchOrThrow(matchId);

        PredictionBucket bucket = PredictionBucket.fromLabel(req.bucket())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Invalid bucket. Allowed values: 0-5, 6-10, 11+"));

        if (req.innings() < 1 || req.innings() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Innings must be 1 or 2");
        }
        if (req.over() < 1 || req.over() > match.getOversLimit()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Over must be between 1 and " + match.getOversLimit());
        }

        // Lock rule: cannot predict a past innings or an over that already has at least one ball bowled.
        if (req.innings() < match.getCurrentInnings()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Innings " + req.innings() + " is already completed and locked");
        }
        List<Ball> existingBalls = ballRepository.findByMatchIdAndInningsAndOverNumberOrderBySeqAsc(
                matchId, req.innings(), req.over());
        if (!existingBalls.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Over " + req.over() + " has already started and predictions are locked");
        }

        // Duplicate prediction check for the current cycle (also backed by DB unique constraint).
        if (predictionRepository.existsByMatchIdAndCycleNumberAndInningsAndOverNumberAndUserId(
                matchId, match.getCycleNumber(), req.innings(), req.over(), user.id())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You already submitted a prediction for Innings " + req.innings() + ", Over " + req.over());
        }

        Prediction prediction = new Prediction(
                matchId, match.getCycleNumber(), user.id(), user.name(), req.innings(), req.over(), bucket.getLabel());
        predictionRepository.save(prediction);
        return PredictionDto.from(prediction);
    }

    @Transactional
    public int scoreCompletedOver(String matchId, int innings, int overNumber) {
        Match match = matchService.getMatchOrThrow(matchId);
        List<Ball> overBalls = ballRepository.findByMatchIdAndInningsAndOverNumberOrderBySeqAsc(
                matchId, innings, overNumber);
        if (overBalls.isEmpty()) {
            return 0;
        }
        int totalRuns = overBalls.stream().mapToInt(Ball::getRuns).sum();
        PredictionBucket actualBucket = PredictionBucket.fromRuns(totalRuns);

        List<Prediction> pending = predictionRepository.findByMatchIdAndCycleNumberAndInningsAndOverNumberAndScoredFalse(
                matchId, match.getCycleNumber(), innings, overNumber);
        if (pending.isEmpty()) {
            return 0;
        }

        for (Prediction p : pending) {
            PredictionBucket picked = PredictionBucket.fromLabel(p.getBucket()).orElse(PredictionBucket.LOW);
            int pts = picked.scoreAgainst(actualBucket);
            p.setScored(true);
            p.setActualRuns(totalRuns);
            p.setActualBucket(actualBucket.getLabel());
            p.setPoints(pts);
            p.setOutcome(pts == 10 ? "exact" : (pts == 3 ? "close" : "miss"));
        }
        predictionRepository.saveAll(pending);

        // Broadcast updated leaderboard + scoring summary in realtime
        LeaderboardResponse lb = getLeaderboard(matchId);
        wsMessageBus.publish(matchId, "leaderboard", null, Map.of(
                "type", "leaderboard",
                "matchId", matchId,
                "innings", innings,
                "over", overNumber,
                "actualRuns", totalRuns,
                "actualBucket", actualBucket.getLabel(),
                "scoredCount", pending.size(),
                "leaderboard", lb.leaderboard()
        ));

        return pending.size();
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId) {
        matchService.getMatchOrThrow(matchId);
        List<Prediction> all = predictionRepository.findByMatchIdOrderByCreatedAtDesc(matchId);

        Map<String, LeaderAcc> accMap = new HashMap<>();
        for (Prediction p : all) {
            LeaderAcc acc = accMap.computeIfAbsent(p.getUserId(), id -> new LeaderAcc(id, p.getUserName()));
            acc.predictionsCount++;
            acc.points += p.getPoints();
            if ("exact".equals(p.getOutcome())) acc.exactHits++;
            if ("close".equals(p.getOutcome())) acc.closeHits++;
        }

        List<LeaderAcc> sorted = new ArrayList<>(accMap.values());
        sorted.sort(Comparator.comparingInt((LeaderAcc a) -> a.points).reversed()
                .thenComparingInt((LeaderAcc a) -> a.exactHits).reversed()
                .thenComparing(a -> a.name.toLowerCase()));

        List<LeaderboardEntry> entries = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            LeaderAcc a = sorted.get(i);
            entries.add(new LeaderboardEntry(i + 1, a.userId, a.name, a.points, a.predictionsCount, a.exactHits, a.closeHits));
        }
        return new LeaderboardResponse(matchId, entries);
    }

    @Transactional(readOnly = true)
    public MyPredictionsResponse getMyPredictions(String matchId, UserPrincipal user) {
        matchService.getMatchOrThrow(matchId);
        List<PredictionDto> mine = predictionRepository.findByMatchIdAndUserIdOrderByCreatedAtDesc(matchId, user.id())
                .stream().map(PredictionDto::from).toList();
        return new MyPredictionsResponse(matchId, mine);
    }

    private static class LeaderAcc {
        final String userId;
        final String name;
        int points, predictionsCount, exactHits, closeHits;
        LeaderAcc(String userId, String name) {
            this.userId = userId;
            this.name = name;
        }
    }
}
