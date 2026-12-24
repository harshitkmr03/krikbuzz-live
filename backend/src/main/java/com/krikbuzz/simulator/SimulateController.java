package com.krikbuzz.simulator;

import com.krikbuzz.ball.BallDtos.BallDto;
import com.krikbuzz.ball.BallDtos.SimulateBallRequest;
import com.krikbuzz.match.MatchService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Admin-only simulation control endpoint (POST /api/matches/:id/simulate).
 * Server-side RBAC enforced by both SecurityConfig and @PreAuthorize("hasRole('ADMIN')").
 */
@RestController
@RequestMapping("/api/matches/{id}")
public class SimulateController {

    private final LiveMatchScheduler scheduler;
    private final MatchService matchService;

    public SimulateController(LiveMatchScheduler scheduler, MatchService matchService) {
        this.scheduler = scheduler;
        this.matchService = matchService;
    }

    @PostMapping("/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> simulateBall(
            @PathVariable String id,
            @RequestBody(required = false) SimulateBallRequest request
    ) {
        BallDto ball = scheduler.triggerManual(id, request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("matchId", id);
        if (ball != null) {
            body.put("ball", ball);
            body.put("seq", ball.seq());
        } else {
            body.put("action", "reset");
        }
        body.put("scoreboard", matchService.getSummary(id));
        return body;
    }

    @PostMapping("/simulator/pause")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> togglePause(@PathVariable String id, @RequestBody(required = false) Map<String, Boolean> req) {
        boolean pause = req != null && Boolean.TRUE.equals(req.get("paused"));
        boolean state = scheduler.setPaused(pause);
        return Map.of("matchId", id, "paused", state);
    }
}
