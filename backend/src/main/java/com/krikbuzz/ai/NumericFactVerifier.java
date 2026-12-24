package com.krikbuzz.ai;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Code-level anti-hallucination guardrail (inspired by FieldOps AI's safety overrides).
 * Extracts every numeric token from an LLM response and ensures it exists inside
 * the set of verified numbers computed from PostgreSQL match data.
 *
 * If the LLM invents ANY unverified number, verification fails and the caller
 * falls back to a strictly DB-derived response or refusal.
 */
public final class NumericFactVerifier {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b");

    private NumericFactVerifier() {}

    public record VerificationResult(boolean verified, int checkedCount, List<String> unverifiedTokens) {}

    public static Set<String> extractNumbers(String text) {
        Set<String> found = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return found;
        }
        Matcher m = NUMBER_PATTERN.matcher(text);
        while (m.find()) {
            found.add(normalizeNumber(m.group()));
        }
        return found;
    }

    public static VerificationResult verify(String answer, Set<String> allowedNumbers) {
        Set<String> normalizedAllowed = new HashSet<>();
        for (String a : allowedNumbers) {
            normalizedAllowed.add(normalizeNumber(a));
        }

        Matcher m = NUMBER_PATTERN.matcher(answer == null ? "" : answer);
        int checked = 0;
        List<String> invalid = new ArrayList<>();
        while (m.find()) {
            checked++;
            String token = normalizeNumber(m.group());
            if (!normalizedAllowed.contains(token)) {
                invalid.add(m.group());
            }
        }
        return new VerificationResult(invalid.isEmpty(), checked, invalid);
    }

    public static String normalizeNumber(String raw) {
        String s = raw.trim();
        if (s.contains(".")) {
            if (s.endsWith(".00")) return s.substring(0, s.length() - 3);
            if (s.endsWith(".0")) return s.substring(0, s.length() - 2);
            if (s.matches("\\d+\\.\\d0")) return s.substring(0, s.length() - 1);
        }
        return s;
    }
}
