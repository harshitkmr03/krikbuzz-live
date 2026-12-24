package com.krikbuzz.chat;

import com.krikbuzz.auth.UserPrincipal;
import com.krikbuzz.chat.ChatDtos.ChatHistoryResponse;
import com.krikbuzz.chat.ChatDtos.SendChatRequest;
import com.krikbuzz.chat.ChatService.PostChatOutcome;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping
    public ChatHistoryResponse getHistory(@PathVariable String id) {
        return new ChatHistoryResponse(id, chatService.getRecentMessages(id));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> sendMessage(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SendChatRequest request
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        PostChatOutcome outcome = chatService.postMessage(id, principal, request.text());

        if (outcome instanceof PostChatOutcome.RateLimited rl) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("error", "Rate limit exceeded: max 5 messages per 10 seconds. Please slow down.");
            body.put("retryAfterSeconds", rl.retryAfterSeconds());
            body.put("status", 429);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(rl.retryAfterSeconds()))
                    .body(body);
        }

        if (outcome instanceof PostChatOutcome.Moderated mod) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("error", mod.reason());
            body.put("moderatedBy", mod.source());
            body.put("status", 422);
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(body);
        }

        PostChatOutcome.Accepted ok = (PostChatOutcome.Accepted) outcome;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", ok.message());
        body.put("remainingInWindow", ok.remaining());
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }
}
