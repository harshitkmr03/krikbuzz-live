package com.krikbuzz.ai;

import com.krikbuzz.ball.Ball;
import com.krikbuzz.ball.BallRepository;
import com.krikbuzz.ws.WsMessageBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Generates ONE line of grounded AI commentary per delivery.
 * Runs asynchronously on aiExecutor — NEVER blocks ball persistence or WebSocket fan-out.
 */
@Service
public class CommentaryService {

    private static final Logger log = LoggerFactory.getLogger(CommentaryService.class);

    private final GeminiClient geminiClient;
    private final BallRepository ballRepository;
    private final WsMessageBus wsMessageBus;

    public CommentaryService(GeminiClient geminiClient,
                             BallRepository ballRepository,
                             WsMessageBus wsMessageBus) {
        this.geminiClient = geminiClient;
        this.ballRepository = ballRepository;
        this.wsMessageBus = wsMessageBus;
    }

    @Async("aiExecutor")
    public void generateAndBroadcastAsync(Ball ball) {
        try {
            String source = "grounded-fallback";
            String line = null;

            if (geminiClient.isConfigured()) {
                String prompt = buildPrompt(ball);
                Optional<String> raw = geminiClient.generateText(prompt);
                if (raw.isPresent()) {
                    String candidate = cleanSingleLine(raw.get());
                    Set<String> allowed = allowedBallNumbers(ball);
                    var verification = NumericFactVerifier.verify(candidate, allowed);
                    if (verification.verified() && candidate.length() >= 10 && candidate.length() <= 220) {
                        line = candidate;
                        source = "gemini";
                    } else {
                        log.debug("Rejected ungrounded Gemini commentary for seq={}: invalid={}",
                                ball.getSeq(), verification.unverifiedTokens());
                    }
                }
            }

            if (line == null) {
                line = buildDeterministicCommentary(ball);
                source = "grounded-fallback";
            }

            ballRepository.updateCommentary(ball.getMatchId(), ball.getSeq(), line, source);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("type", "commentary");
            payload.put("matchId", ball.getMatchId());
            payload.put("seq", ball.getSeq());
            payload.put("commentary", line);
            payload.put("source", source);
            wsMessageBus.publish(ball.getMatchId(), "commentary", ball.getSeq(), payload);
        } catch (Exception ex) {
            log.warn("Async commentary error for match={} seq={}: {}", ball.getMatchId(), ball.getSeq(), ex.getMessage());
        }
    }

    private String buildPrompt(Ball b) {
        return """
                Write EXACTLY ONE energetic cricket broadcast commentary sentence (max 24 words) using ONLY the facts below.
                Do NOT invent fielders, speeds, shot distances, records, or any number not listed here.
                Facts:
                - Over: %s
                - Bowler: %s
                - Batter: %s
                - Runs this ball: %d (bat: %d, extra: %d, extraType: %s)
                - Wicket: %s (type: %s, dismissed: %s)
                - Team score after ball: %s %d/%d (CRR %.2f)
                """.formatted(
                b.getOversText(), b.getBowler(), b.getBatter(),
                b.getRuns(), b.getBatRuns(), b.getExtraRuns(),
                b.getExtraType() != null ? b.getExtraType() : "none",
                b.isWicket(), b.getWicketType() != null ? b.getWicketType() : "none",
                b.getDismissedBatter() != null ? b.getDismissedBatter() : "none",
                b.getBattingTeam(), b.getTeamScore(), b.getTeamWickets(), b.getRunRate()
        );
    }

    private Set<String> allowedBallNumbers(Ball b) {
        Set<String> allowed = new HashSet<>();
        allowed.add("0");
        allowed.add("1");
        allowed.add("2");
        allowed.add("3");
        allowed.add("4");
        allowed.add("6");
        allowed.add(String.valueOf(b.getRuns()));
        allowed.add(String.valueOf(b.getBatRuns()));
        allowed.add(String.valueOf(b.getExtraRuns()));
        allowed.add(String.valueOf(b.getTeamScore()));
        allowed.add(String.valueOf(b.getTeamWickets()));
        allowed.add(String.valueOf(b.getOverNumber()));
        allowed.add(String.valueOf(b.getBallInOver()));
        allowed.add(b.getOversText());
        allowed.add(String.valueOf(b.getRunRate()));
        return allowed;
    }

    private String cleanSingleLine(String raw) {
        String s = raw.replaceAll("\\s+", " ").trim();
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() > 2) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    public static String buildDeterministicCommentary(Ball b) {
        String scoreTag = b.getBattingTeam() + " " + b.getTeamScore() + "/" + b.getTeamWickets() + " (" + b.getOversText() + ")";
        if (b.isWicket()) {
            String dismissed = b.getDismissedBatter() != null ? b.getDismissedBatter() : b.getBatter();
            String how = switch (b.getWicketType() != null ? b.getWicketType() : "out") {
                case "bowled" -> "clean bowled by " + b.getBowler();
                case "caught" -> "caught off " + b.getBowler();
                case "lbw" -> "trapped LBW by " + b.getBowler();
                case "stumped" -> "stumped off " + b.getBowler();
                case "runout" -> "run out after a sharp piece of fielding";
                default -> "dismissed off " + b.getBowler();
            };
            return "WICKET! " + dismissed + " is " + how + " — big breakthrough! " + scoreTag + ".";
        }
        if ("wide".equalsIgnoreCase(b.getExtraType())) {
            return "Wide ball from " + b.getBowler() + ", " + b.getRuns() + " extra run(s) to " + b.getBattingTeam() + ". " + scoreTag + ".";
        }
        if ("noball".equalsIgnoreCase(b.getExtraType())) {
            return "No-ball from " + b.getBowler() + "! " + b.getRuns() + " added to the total, free hit atmosphere. " + scoreTag + ".";
        }
        if ("bye".equalsIgnoreCase(b.getExtraType()) || "legbye".equalsIgnoreCase(b.getExtraType())) {
            return b.getRuns() + " " + b.getExtraType() + "(s) sneaked by " + b.getBatter() + " off " + b.getBowler() + ". " + scoreTag + ".";
        }
        int pick = Math.abs(b.getSeq()) % 3;
        return switch (b.getBatRuns()) {
            case 6 -> switch (pick) {
                case 0 -> "SIX! " + b.getBatter() + " launches " + b.getBowler() + " straight over the ropes! " + scoreTag + ".";
                case 1 -> "MASSIVE SIX! " + b.getBatter() + " sends " + b.getBowler() + " soaring into the crowd! " + scoreTag + ".";
                default -> "ALL THE WAY FOR 6! Pure timing from " + b.getBatter() + " against " + b.getBowler() + ". " + scoreTag + ".";
            };
            case 4 -> switch (pick) {
                case 0 -> "FOUR! Crisp drive by " + b.getBatter() + " off " + b.getBowler() + ", racing to the fence. " + scoreTag + ".";
                case 1 -> "FOUR! " + b.getBatter() + " finds the gap cleanly against " + b.getBowler() + "! " + scoreTag + ".";
                default -> "Cracking boundary! " + b.getBatter() + " picks up 4 off " + b.getBowler() + ". " + scoreTag + ".";
            };
            case 3 -> "Three runs! Hard running between the wickets by " + b.getBatter() + " off " + b.getBowler() + ". " + scoreTag + ".";
            case 2 -> "Good placement by " + b.getBatter() + " off " + b.getBowler() + ", comes back comfortably for 2. " + scoreTag + ".";
            case 1 -> switch (pick) {
                case 0 -> b.getBatter() + " rotates strike with a neat single off " + b.getBowler() + ". " + scoreTag + ".";
                case 1 -> "Quiet single taken by " + b.getBatter() + " against " + b.getBowler() + ". " + scoreTag + ".";
                default -> "Worked away for 1 by " + b.getBatter() + ", keeping the board ticking. " + scoreTag + ".";
            };
            default -> switch (pick) {
                case 0 -> "Dot ball! Tight line from " + b.getBowler() + " keeps " + b.getBatter() + " quiet. " + scoreTag + ".";
                case 1 -> "No run — " + b.getBowler() + " hits a disciplined length against " + b.getBatter() + ". " + scoreTag + ".";
                default -> "Solid defense by " + b.getBatter() + " off " + b.getBowler() + ", dot ball. " + scoreTag + ".";
            };
        };
    }
}
