package com.krikbuzz.push;

import com.krikbuzz.auth.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/push")
public class PushController {

    public record SubscribeKeys(@NotBlank String p256dh, @NotBlank String auth) {}
    public record SubscribeRequest(
            @NotBlank String endpoint,
            @Valid SubscribeKeys keys,
            String matchId
    ) {}
    public record UnsubscribeRequest(@NotBlank String endpoint) {}

    private final PushService pushService;

    public PushController(PushService pushService) {
        this.pushService = pushService;
    }

    @GetMapping("/public-key")
    public Map<String, Object> publicKey() {
        String key = pushService.getPublicKey();
        return Map.of("publicKey", key, "enabled", !key.isBlank());
    }

    @PostMapping("/subscribe")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> subscribe(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SubscribeRequest request
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        String matchId = (request.matchId() != null && !request.matchId().isBlank()) ? request.matchId() : "demo";
        pushService.subscribe(principal.id(), matchId, request.endpoint(), request.keys().p256dh(), request.keys().auth());
        return Map.of("subscribed", true, "matchId", matchId);
    }

    @PostMapping("/unsubscribe")
    public Map<String, Object> unsubscribe(@Valid @RequestBody UnsubscribeRequest request) {
        pushService.unsubscribe(request.endpoint());
        return Map.of("subscribed", false);
    }
}
