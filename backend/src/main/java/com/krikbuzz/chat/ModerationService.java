package com.krikbuzz.chat;

import com.krikbuzz.ai.GeminiClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Two-layer chat moderation:
 * Layer 1 (deterministic, <1ms): normalizes leetspeak / repeated chars and blocks profanity,
 *          slurs, violent threats, harassment, and common Hinglish abuse.
 * Layer 2 (Gemini, when API key configured): catches subtle contextual abuse/hate speech.
 *
 * Returns a blocked result -> ChatController responds HTTP 422 Unprocessable Entity.
 */
@Service
public class ModerationService {

    public record ModerationDecision(boolean allowed, String reason, String source) {}

    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            // English profanity, slurs, harassment, threats
            word("fuck\\w*"),
            word("shit\\w*"),
            word("bitch\\w*"),
            word("bastard\\w*"),
            word("asshole\\w*"),
            word("dick\\w*"),
            word("cunt\\w*"),
            word("slut\\w*"),
            word("whore\\w*"),
            word("motherfucker\\w*"),
            word("retard\\w*"),
            word("nigger\\w*"),
            word("faggot\\w*"),
            word("moron\\w*"),
            word("idiots?"),
            word("losers?"),
            word("kill\\s+yourself"),
            word("kys"),
            word("go\\s+die"),
            word("i\\s+will\\s+kill\\s+you"),
            word("hate\\s+you\\s+die"),
            // Common Hinglish cricket-chat abuse
            word("mc"),
            word("bc"),
            word("bkl"),
            word("madarchod\\w*"),
            word("behenchod\\w*"),
            word("bhenchod\\w*"),
            word("chutiya\\w*"),
            word("gandu\\w*"),
            word("harami\\w*"),
            word("kamina\\w*"),
            word("kutta\\w*"),
            word("saala\\w*"),
            word("randi\\w*"),
            word("bhosd\\w*"),
            word("lodu\\w*"),
            // Scam / spam links
            Pattern.compile("(?i)(free\\s+crypto|betting\\s+tip|guaranteed\\s+win|whatsapp\\s*\\+?\\d{8,}|telegram\\.me/|t\\.me/)")
    );

    private final GeminiClient geminiClient;

    public ModerationService(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    private static Pattern word(String regex) {
        return Pattern.compile("(?i)\\b" + regex + "\\b");
    }

    public ModerationDecision evaluate(String rawText) {
        String normalized = normalizeForCheck(rawText);

        // Layer 1: Fast deterministic safety check (zero API latency)
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(normalized).find() || pattern.matcher(rawText).find()) {
                return new ModerationDecision(false,
                        "Message blocked by moderation: abusive, hateful, or spam content is not allowed.",
                        "rule-filter");
            }
        }

        // Layer 2: Optional Gemini contextual moderation when configured
        if (geminiClient.isConfigured()) {
            String prompt = """
                    You are a strict live-sports chat moderator.
                    Classify whether the following fan message contains abuse, harassment, hate speech, threats, profanity, or spam.
                    Normal cricket banter like "What a six!", "Bumrah is fire", "bad over", "oh no dropped catch" is ALLOWED.
                    Reply with ONLY valid JSON: {"allowed": true|false, "reason": "short safe reason"}
                    Message: "%s"
                    """.formatted(rawText.replace("\"", "'"));

            Optional<String> reply = geminiClient.generateText(prompt);
            if (reply.isPresent()) {
                String lower = reply.get().toLowerCase();
                if (lower.contains("\"allowed\": false") || lower.contains("\"allowed\":false")) {
                    return new ModerationDecision(false,
                            "Message blocked by AI moderation: please keep fan chat respectful.",
                            "gemini-moderation");
                }
                return new ModerationDecision(true, null, "gemini-moderation");
            }
        }

        return new ModerationDecision(true, null, "rule-filter");
    }

    static String normalizeForCheck(String input) {
        String s = input.toLowerCase();
        // Common leetspeak & obfuscation normalization
        s = s.replace('@', 'a')
                .replace('4', 'a')
                .replace('3', 'e')
                .replace('1', 'i')
                .replace('!', 'i')
                .replace('0', 'o')
                .replace('$', 's')
                .replace('5', 's')
                .replace('*', 'u');
        // Strip separators inserted inside words like f.u.c.k or b_c
        s = s.replaceAll("[^a-z0-9\\s]", "");
        // Collapse 3+ repeated letters (e.g., fuuuuck -> fuuck)
        s = s.replaceAll("(.)\\1{2,}", "$1$1");
        return s;
    }
}
