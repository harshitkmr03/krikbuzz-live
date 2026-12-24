package com.krikbuzz.ws;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Pure replay-before-live state machine per WebSocket session.
 * Unit-testable without mocks or sockets!
 *
 * Protocol:
 * 1. Register session with replaying=true BEFORE querying DB for seq > since.
 * 2. Any live balls arriving during the DB query are queued in pendingLiveBalls.
 * 3. After DB rows are sent, finishReplay() drains queued balls with seq > lastSentSeq
 *    in strict ascending order and flips replaying=false atomically.
 */
public class ReplaySessionState {

    public record BufferedBall(int seq, String jsonPayload) {}

    private final String sessionId;
    private final String matchId;
    private volatile boolean replaying;
    private int lastSentSeq;
    private final Queue<BufferedBall> pendingLiveBalls = new ConcurrentLinkedQueue<>();

    public ReplaySessionState(String sessionId, String matchId, int initialLastSeq, boolean startReplaying) {
        this.sessionId = sessionId;
        this.matchId = matchId;
        this.lastSentSeq = initialLastSeq;
        this.replaying = startReplaying;
    }

    public String getSessionId() { return sessionId; }
    public String getMatchId() { return matchId; }
    public synchronized int getLastSentSeq() { return lastSentSeq; }
    public synchronized boolean isReplaying() { return replaying; }

    /**
     * Marks a replayed ball as sent if strictly newer than lastSentSeq.
     * Returns true if caller should transmit the payload.
     */
    public synchronized boolean tryAcceptBall(int seq) {
        if (seq <= lastSentSeq) {
            return false;
        }
        lastSentSeq = seq;
        return true;
    }

    /**
     * Handles an incoming live ball event.
     * Returns true if the caller should send immediately; false if buffered during replay or duplicate.
     */
    public synchronized boolean enqueueOrAcceptLiveBall(int seq, String jsonPayload) {
        if (replaying) {
            pendingLiveBalls.add(new BufferedBall(seq, jsonPayload));
            return false;
        }
        return tryAcceptBall(seq);
    }

    /**
     * Atomically drains buffered live balls in strict seq ASC order, deduplicating against lastSentSeq,
     * and transitions the session into live mode.
     */
    public synchronized List<BufferedBall> finishReplayAndDrain() {
        List<BufferedBall> toSend = new ArrayList<>();
        List<BufferedBall> drained = new ArrayList<>();
        BufferedBall next;
        while ((next = pendingLiveBalls.poll()) != null) {
            drained.add(next);
        }
        drained.sort(Comparator.comparingInt(BufferedBall::seq));
        for (BufferedBall ball : drained) {
            if (ball.seq() > lastSentSeq) {
                lastSentSeq = ball.seq();
                toSend.add(ball);
            }
        }
        this.replaying = false;
        return toSend;
    }
}
