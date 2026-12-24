package com.krikbuzz.health;

import com.krikbuzz.config.AppProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class HealthController {

    private final AppProperties props;

    public HealthController(AppProperties props) {
        this.props = props;
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ok");
        body.put("instance", props.getInstanceId());
        body.put("redisPubSub", props.getRedis().isEnabled() && !props.getRedis().getUrl().isBlank());
        body.put("aiProvider", props.getAi().getGeminiApiKey().isBlank() ? "grounded-fallback" : "gemini");
        body.put("timestamp", Instant.now().toString());
        return body;
    }
}
