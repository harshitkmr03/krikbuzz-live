package com.krikbuzz.prediction;

import java.util.Optional;

public enum PredictionBucket {
    LOW("0-5", 0),
    MEDIUM("6-10", 1),
    HIGH("11+", 2);

    private final String label;
    private final int index;

    PredictionBucket(String label, int index) {
        this.label = label;
        this.index = index;
    }

    public String getLabel() { return label; }
    public int getIndex() { return index; }

    public static Optional<PredictionBucket> fromLabel(String raw) {
        if (raw == null) return Optional.empty();
        String normalized = raw.trim();
        for (PredictionBucket b : values()) {
            if (b.label.equals(normalized)) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    public static PredictionBucket fromRuns(int runs) {
        if (runs <= 5) return LOW;
        if (runs <= 10) return MEDIUM;
        return HIGH;
    }

    /**
     * Exact bucket: 10 pts
     * Adjacent bucket: 3 pts
     * Otherwise: 0 pts
     */
    public int scoreAgainst(PredictionBucket actual) {
        int diff = Math.abs(this.index - actual.index);
        if (diff == 0) return 10;
        if (diff == 1) return 3;
        return 0;
    }
}
