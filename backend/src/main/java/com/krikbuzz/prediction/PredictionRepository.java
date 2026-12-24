package com.krikbuzz.prediction;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PredictionRepository extends JpaRepository<Prediction, String> {

    boolean existsByMatchIdAndCycleNumberAndInningsAndOverNumberAndUserId(
            String matchId, int cycleNumber, int innings, int overNumber, String userId);

    List<Prediction> findByMatchIdAndCycleNumberAndInningsAndOverNumberAndScoredFalse(
            String matchId, int cycleNumber, int innings, int overNumber);

    List<Prediction> findByMatchIdOrderByCreatedAtDesc(String matchId);

    List<Prediction> findByMatchIdAndUserIdOrderByCreatedAtDesc(String matchId, String userId);

    void deleteByMatchIdAndScoredFalse(String matchId);

    void deleteByMatchId(String matchId);
}
