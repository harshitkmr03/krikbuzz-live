package com.krikbuzz;

import com.krikbuzz.ai.NumericFactVerifier;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class NumericFactVerifierTest {

    @Test
    void approvesAnswerWhoseNumbersExistInVerifiedFacts() {
        Set<String> allowed = Set.of("32", "14", "228.57", "3", "2");
        var res = NumericFactVerifier.verify("Virat Kohli has scored 32 runs off 14 balls with 3 fours and 2 sixes (SR 228.57).", allowed);
        assertTrue(res.verified());
        assertEquals(5, res.checkedCount());
        assertTrue(res.unverifiedTokens().isEmpty());
    }

    @Test
    void rejectsHallucinatedNumberNotPresentInDatabase() {
        Set<String> allowed = Set.of("32", "14");
        var res = NumericFactVerifier.verify("Virat Kohli scored 32 off 14 balls and averages 58.4 in T20Is.", allowed);
        assertFalse(res.verified());
        assertTrue(res.unverifiedTokens().contains("58.4"));
    }
}
