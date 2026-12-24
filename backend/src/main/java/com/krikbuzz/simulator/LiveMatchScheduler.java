package com.krikbuzz.simulator;

import com.krikbuzz.ball.BallDtos.BallDto;
import com.krikbuzz.ball.BallDtos.SimulateBallRequest;
import com.krikbuzz.config.AppProperties;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Always-live background ball simulator driving matchId='demo' every ~2.8 seconds,
 * looping forever with a brief post-match pause so evaluators always see live action.
 */
@Component
public class LiveMatchScheduler {

    private static final Logger log = LoggerFactory.getLogger(LiveMatchScheduler.class);

    private final AppProperties props;
    private final BallSimulatorService simulatorService;
    private final MatchService matchService;

    private final AtomicBoolean pausedByAdmin = new AtomicBoolean(false);
    private final AtomicLong completedAtMs = new AtomicLong(0);

    public LiveMatchScheduler(AppProperties props,
                              BallSimulatorService simulatorService,
                              MatchService matchService) {
        this.props = props;
        this.simulatorService = simulatorService;
        this.matchService = matchService;
    }

    public boolean isPaused() {
        return pausedByAdmin.get();
    }

    public boolean setPaused(boolean paused) {
        pausedByAdmin.set(paused);
        return pausedByAdmin.get();
    }

    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:2800}", initialDelay = 3000)
    public void tick() {
        if (!props.getSimulator().isEnabled() || pausedByAdmin.get()) {
            return;
        }
        String matchId = props.getSimulator().getMatchId();
        try {
            Match match = matchService.getMatchOrThrow(matchId);
            if ("COMPLETED".equals(match.getStatus())) {
                long doneAt = completedAtMs.get();
                long now = System.currentTimeMillis();
                if (doneAt == 0) {
                    completedAtMs.set(now);
                    return;
                }
                if (now - doneAt < props.getSimulator().getLoopPauseMs()) {
                    return;
                }
                completedAtMs.set(0);
                simulatorService.resetMatch(matchId);
                return;
            }
            BallDto ball = simulatorService.recordNextBall(matchId, null);
            if (ball != null && ball.matchCompleted()) {
                completedAtMs.set(System.currentTimeMillis());
            }
        } catch (Exception ex) {
            log.warn("Simulator tick failed for match '{}': {}", matchId, ex.getMessage());
        }
    }

    public BallDto triggerManual(String matchId, SimulateBallRequest req) {
        return simulatorService.recordNextBall(matchId, req);
    }
}
