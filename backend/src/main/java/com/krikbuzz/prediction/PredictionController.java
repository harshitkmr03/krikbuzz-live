package com.krikbuzz.prediction;

import com.krikbuzz.auth.UserPrincipal;
import com.krikbuzz.prediction.PredictionDtos.CreatePredictionRequest;
import com.krikbuzz.prediction.PredictionDtos.LeaderboardResponse;
import com.krikbuzz.prediction.PredictionDtos.MyPredictionsResponse;
import com.krikbuzz.prediction.PredictionDtos.PredictionDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/matches/{id}")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping("/predictions")
    @ResponseStatus(HttpStatus.CREATED)
    public PredictionDto submitPrediction(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePredictionRequest request
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return predictionService.placePrediction(id, principal, request);
    }

    @GetMapping("/predictions/mine")
    public MyPredictionsResponse getMyPredictions(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return predictionService.getMyPredictions(id, principal);
    }

    @GetMapping("/leaderboard")
    public LeaderboardResponse getLeaderboard(@PathVariable String id) {
        return predictionService.getLeaderboard(id);
    }
}
