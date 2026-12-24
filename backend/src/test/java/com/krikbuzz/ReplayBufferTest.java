package com.krikbuzz;

import com.krikbuzz.ws.ReplaySessionState;
import com.krikbuzz.ws.ReplaySessionState.BufferedBall;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReplayBufferTest {

    @Test
    void replaysMissedBallsBeforeDrainingBufferedLiveBallsWithoutDuplicates() {
        // Client reconnects saying last seen seq = 2
        ReplaySessionState state = new ReplaySessionState("s1", "demo", 2, true);

        // Live balls 4 and 5 arrive DURING the DB query (must be buffered, not sent early)
        assertFalse(state.enqueueOrAcceptLiveBall(4, "{\"seq\":4}"));
        assertFalse(state.enqueueOrAcceptLiveBall(5, "{\"seq\":5}"));
        // Duplicate of seq 4 also arrives while replaying
        assertFalse(state.enqueueOrAcceptLiveBall(4, "{\"seq\":4}"));

        // DB replay returns seq 3 and seq 4
        assertTrue(state.tryAcceptBall(3));
        assertTrue(state.tryAcceptBall(4));
        // Old ball seq 2 is rejected
        assertFalse(state.tryAcceptBall(2));

        // Finish replay -> only seq 5 should be drained (seq 4 deduplicated!)
        List<BufferedBall> drained = state.finishReplayAndDrain();
        assertEquals(1, drained.size());
        assertEquals(5, drained.get(0).seq());
        assertFalse(state.isReplaying());

        // Now live mode: seq 5 rejected as duplicate, seq 6 accepted immediately
        assertFalse(state.enqueueOrAcceptLiveBall(5, "{\"seq\":5}"));
        assertTrue(state.enqueueOrAcceptLiveBall(6, "{\"seq\":6}"));
        assertEquals(6, state.getLastSentSeq());
    }
}
