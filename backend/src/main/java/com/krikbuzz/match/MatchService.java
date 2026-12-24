package com.krikbuzz.match;

import com.krikbuzz.ball.Ball;
import com.krikbuzz.ball.BallRepository;
import com.krikbuzz.match.MatchStateDtos.*;
import com.krikbuzz.match.ScorecardCalculator.BatterStat;
import com.krikbuzz.match.ScorecardCalculator.BowlerStat;
import com.krikbuzz.match.ScorecardCalculator.InningsCard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;

    public MatchService(MatchRepository matchRepository, BallRepository ballRepository) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional(readOnly = true)
    public List<MatchSummaryDto> listMatches() {
        return matchRepository.findAll().stream()
                .map(this::buildSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public Match getMatchOrThrow(String matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));
    }

    @Transactional(readOnly = true)
    public MatchSummaryDto getSummary(String matchId) {
        return buildSummary(getMatchOrThrow(matchId));
    }

    @Transactional(readOnly = true)
    public ScorecardResponse getScorecard(String matchId) {
        Match match = getMatchOrThrow(matchId);
        List<Ball> allBalls = ballRepository.findByMatchIdOrderBySeqAsc(matchId);
        InningsCard inn1 = ScorecardCalculator.buildInningsCard(1, match.getTeamA(), match.getTeamB(), allBalls);
        List<InningsCard> cards = new ArrayList<>();
        cards.add(inn1);
        if (match.getCurrentInnings() >= 2 || allBalls.stream().anyMatch(b -> b.getInnings() == 2)) {
            InningsCard inn2 = ScorecardCalculator.buildInningsCard(2, match.getTeamB(), match.getTeamA(), allBalls);
            cards.add(inn2);
        }
        return new ScorecardResponse(buildSummary(match, allBalls), cards);
    }

    public MatchSummaryDto buildSummary(Match match) {
        List<Ball> allBalls = ballRepository.findByMatchIdOrderBySeqAsc(match.getId());
        return buildSummary(match, allBalls);
    }

    public MatchSummaryDto buildSummary(Match match, List<Ball> allBalls) {
        int innings = match.getCurrentInnings();
        String defaultBat = innings == 1 ? match.getTeamA() : match.getTeamB();
        String defaultBowl = innings == 1 ? match.getTeamB() : match.getTeamA();
        InningsCard card = ScorecardCalculator.buildInningsCard(innings, defaultBat, defaultBowl, allBalls);

        int maxLegalBalls = match.getOversLimit() * 6;
        Integer runsNeeded = null;
        Integer ballsRemaining = null;
        Double rrr = null;
        if (innings == 2 && match.getTargetRuns() != null) {
            runsNeeded = Math.max(0, match.getTargetRuns() - card.runs());
            ballsRemaining = Math.max(0, maxLegalBalls - card.legalBalls());
            if (ballsRemaining > 0 && runsNeeded > 0) {
                rrr = ScorecardCalculator.round2((runsNeeded * 6.0) / ballsRemaining);
            } else {
                rrr = 0.0;
            }
        }

        List<Ball> currentInningsBalls = allBalls.stream().filter(b -> b.getInnings() == innings).toList();
        int fromIdx = Math.max(0, currentInningsBalls.size() - 8);
        List<String> recent = currentInningsBalls.subList(fromIdx, currentInningsBalls.size())
                .stream().map(Ball::getShortCode).toList();

        ActivePlayer striker = null;
        ActivePlayer nonStriker = null;
        ActiveBowler bowler = null;
        if (!currentInningsBalls.isEmpty()) {
            Ball last = currentInningsBalls.get(currentInningsBalls.size() - 1);
            BatterStat s = findBatter(card, last.getBatter());
            BatterStat ns = findBatter(card, last.getNonStriker());
            BowlerStat bw = findBowler(card, last.getBowler());
            if (s != null) {
                striker = new ActivePlayer(s.name(), s.runs(), s.balls(), s.fours(), s.sixes(), s.strikeRate());
            }
            if (ns != null) {
                nonStriker = new ActivePlayer(ns.name(), ns.runs(), ns.balls(), ns.fours(), ns.sixes(), ns.strikeRate());
            }
            if (bw != null) {
                bowler = new ActiveBowler(bw.name(), bw.overs(), bw.runsConceded(), bw.wickets(), bw.economy());
            }
        }

        int currentOver = Math.min(match.getOversLimit(), (card.legalBalls() / 6) + 1);
        int nextPredictableOver = (card.legalBalls() / 6) + 2;
        if (card.legalBalls() == 0) {
            nextPredictableOver = 1;
        }
        if (nextPredictableOver > match.getOversLimit()) {
            nextPredictableOver = match.getOversLimit();
        }

        return new MatchSummaryDto(
                match.getId(),
                match.getTitle(),
                match.getTeamA(),
                match.getTeamAShort(),
                match.getTeamB(),
                match.getTeamBShort(),
                match.getVenue(),
                match.getToss(),
                match.getFormat(),
                match.getOversLimit(),
                match.getStatus(),
                innings,
                match.getLastSeq(),
                card.runs(),
                card.wickets(),
                card.legalBalls(),
                card.overs(),
                card.runRate(),
                rrr,
                match.getTargetRuns(),
                runsNeeded,
                ballsRemaining,
                card.battingTeam(),
                card.bowlingTeam(),
                match.getResultText(),
                currentOver,
                nextPredictableOver,
                match.getCycleNumber(),
                recent,
                striker,
                nonStriker,
                bowler,
                match.getUpdatedAt()
        );
    }

    private BatterStat findBatter(InningsCard card, String name) {
        return card.batters().stream().filter(b -> b.name().equals(name)).findFirst().orElse(null);
    }

    private BowlerStat findBowler(InningsCard card, String name) {
        return card.bowlers().stream().filter(b -> b.name().equals(name)).findFirst().orElse(null);
    }
}
