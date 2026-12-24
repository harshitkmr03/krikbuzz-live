package com.krikbuzz.chat;

import com.krikbuzz.auth.UserPrincipal;
import com.krikbuzz.chat.ChatDtos.ChatMessageDto;
import com.krikbuzz.chat.ModerationService.ModerationDecision;
import com.krikbuzz.chat.SlidingWindowRateLimiter.RateLimitResult;
import com.krikbuzz.match.MatchService;
import com.krikbuzz.ws.WsMessageBus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ChatService {

    public sealed interface PostChatOutcome {
        record Accepted(ChatMessageDto message, int remaining) implements PostChatOutcome {}
        record RateLimited(long retryAfterSeconds) implements PostChatOutcome {}
        record Moderated(String reason, String source) implements PostChatOutcome {}
    }

    private final ChatRepository chatRepository;
    private final MatchService matchService;
    private final SlidingWindowRateLimiter rateLimiter;
    private final ModerationService moderationService;
    private final WsMessageBus wsMessageBus;

    public ChatService(ChatRepository chatRepository,
                       MatchService matchService,
                       SlidingWindowRateLimiter rateLimiter,
                       ModerationService moderationService,
                       WsMessageBus wsMessageBus) {
        this.chatRepository = chatRepository;
        this.matchService = matchService;
        this.rateLimiter = rateLimiter;
        this.moderationService = moderationService;
        this.wsMessageBus = wsMessageBus;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getRecentMessages(String matchId) {
        matchService.getMatchOrThrow(matchId);
        List<ChatMessage> desc = chatRepository.findTop60ByMatchIdOrderByCreatedAtDesc(matchId);
        List<ChatMessageDto> asc = new ArrayList<>(desc.stream().map(ChatMessageDto::from).toList());
        Collections.reverse(asc);
        return asc;
    }

    @Transactional
    public PostChatOutcome postMessage(String matchId, UserPrincipal user, String rawText) {
        matchService.getMatchOrThrow(matchId);
        String text = rawText.trim();

        // 1. Sliding-window rate limit (5 messages / 10 seconds per user per match -> HTTP 429)
        String key = matchId + ":" + user.id();
        RateLimitResult rl = rateLimiter.tryAcquire(key);
        if (!rl.allowed()) {
            return new PostChatOutcome.RateLimited(rl.retryAfterSeconds());
        }

        // 2. Two-layer moderation (rule filter + Gemini -> HTTP 422)
        ModerationDecision decision = moderationService.evaluate(text);
        if (!decision.allowed()) {
            return new PostChatOutcome.Moderated(decision.reason(), decision.source());
        }

        // 3. Persist & broadcast in real time
        ChatMessage saved = chatRepository.save(new ChatMessage(matchId, user.id(), user.name(), user.role().getValue(), text));
        ChatMessageDto dto = ChatMessageDto.from(saved);

        wsMessageBus.publish(matchId, "chat", null, Map.of(
                "type", "chat",
                "matchId", matchId,
                "message", dto
        ));

        return new PostChatOutcome.Accepted(dto, rl.remaining());
    }
}
