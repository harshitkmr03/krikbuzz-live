package com.krikbuzz.prediction;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

public class PredictionDtos {

    public record CreatePredictionRequest(
            @NotNull(message = "innings is required")
            @Min(value = 1, message = "innings must be 1 or 2")
            Integer innings,

            @NotNull(message = "over is required")
            @Min(value = 1, message = "over must be at least 1")
            Integer over,

            @NotBlank(message = "bucket must be 0-5, 6-10, or 11+")
            String bucket
    ) {}

    public record PredictionDto(
            String id,
            String matchId,
            int cycleNumber,
            String userId,
            String userName,
            int innings,
            int over,
            String bucket,
            boolean scored,
            Integer actualRuns,
            String actualBucket,
            int points,
            String outcome,
            Instant createdAt
    ) {
        public static PredictionDto from(Prediction p) {
            return new PredictionDto(
                    p.getId(), p.getMatchId(), p.getCycleNumber(), p.getUserId(), p.getUserName(),
                    p.getInnings(), p.getOverNumber(), p.getBucket(), p.isScored(),
                    p.getActualRuns(), p.getActualBucket(), p.getPoints(), p.getOutcome(),
                    p.getCreatedAt()
            );
        }
    }

    public record LeaderboardEntry(
            int rank,
            String userId,
            String name,
            int points,
            int predictionsCount,
            int exactHits,
            int closeHits
    ) {}

    public record LeaderboardResponse(
            String matchId,
            List<LeaderboardEntry> leaderboard
    ) {}

    public record MyPredictionsResponse(
            String matchId,
            List<PredictionDto> predictions
    ) {}
}
