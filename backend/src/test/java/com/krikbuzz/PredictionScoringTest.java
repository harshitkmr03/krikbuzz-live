package com.krikbuzz;

import com.krikbuzz.prediction.PredictionBucket;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PredictionScoringTest {

    @Test
    void mapsRunsToBucketsCorrectly() {
        assertEquals(PredictionBucket.LOW, PredictionBucket.fromRuns(0));
        assertEquals(PredictionBucket.LOW, PredictionBucket.fromRuns(5));
        assertEquals(PredictionBucket.MEDIUM, PredictionBucket.fromRuns(6));
        assertEquals(PredictionBucket.MEDIUM, PredictionBucket.fromRuns(10));
        assertEquals(PredictionBucket.HIGH, PredictionBucket.fromRuns(11));
        assertEquals(PredictionBucket.HIGH, PredictionBucket.fromRuns(24));
    }

    @Test
    void awardsExactTenAdjacentThreeOppositeZero() {
        assertEquals(10, PredictionBucket.LOW.scoreAgainst(PredictionBucket.LOW));
        assertEquals(10, PredictionBucket.MEDIUM.scoreAgainst(PredictionBucket.MEDIUM));
        assertEquals(10, PredictionBucket.HIGH.scoreAgainst(PredictionBucket.HIGH));

        assertEquals(3, PredictionBucket.LOW.scoreAgainst(PredictionBucket.MEDIUM));
        assertEquals(3, PredictionBucket.MEDIUM.scoreAgainst(PredictionBucket.LOW));
        assertEquals(3, PredictionBucket.MEDIUM.scoreAgainst(PredictionBucket.HIGH));
        assertEquals(3, PredictionBucket.HIGH.scoreAgainst(PredictionBucket.MEDIUM));

        assertEquals(0, PredictionBucket.LOW.scoreAgainst(PredictionBucket.HIGH));
        assertEquals(0, PredictionBucket.HIGH.scoreAgainst(PredictionBucket.LOW));
    }
}
