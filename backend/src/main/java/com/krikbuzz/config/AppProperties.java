package com.krikbuzz.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String instanceId = "instance-1";
    private String corsOrigin = "*";
    private Jwt jwt = new Jwt();
    private Admin admin = new Admin();
    private Simulator simulator = new Simulator();
    private Redis redis = new Redis();
    private Ai ai = new Ai();
    private Chat chat = new Chat();
    private Push push = new Push();

    public static class Jwt {
        private String secret = "krikbuzz-dev-secret-change-in-production-at-least-32-characters-long!";
        private long expirationMs = 604800000L;

        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getExpirationMs() { return expirationMs; }
        public void setExpirationMs(long expirationMs) { this.expirationMs = expirationMs; }
    }

    public static class Admin {
        private String email = "admin@krikbuzz.live";
        private String password = "Admin@12345";
        private String name = "Match Admin";

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    public static class Simulator {
        private boolean enabled = true;
        private String matchId = "demo";
        private long intervalMs = 2800L;
        private long loopPauseMs = 10000L;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getMatchId() { return matchId; }
        public void setMatchId(String matchId) { this.matchId = matchId; }
        public long getIntervalMs() { return intervalMs; }
        public void setIntervalMs(long intervalMs) { this.intervalMs = intervalMs; }
        public long getLoopPauseMs() { return loopPauseMs; }
        public void setLoopPauseMs(long loopPauseMs) { this.loopPauseMs = loopPauseMs; }
    }

    public static class Redis {
        private boolean enabled = false;
        private String url = "";
        private String channel = "krikbuzz:events";

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getChannel() { return channel; }
        public void setChannel(String channel) { this.channel = channel; }
    }

    public static class Ai {
        private String geminiApiKey = "";
        private String geminiModel = "gemini-2.0-flash";
        private int timeoutMs = 5500;

        public String getGeminiApiKey() { return geminiApiKey; }
        public void setGeminiApiKey(String geminiApiKey) { this.geminiApiKey = geminiApiKey; }
        public String getGeminiModel() { return geminiModel; }
        public void setGeminiModel(String geminiModel) { this.geminiModel = geminiModel; }
        public int getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
    }

    public static class Chat {
        private int maxMessages = 5;
        private int windowSeconds = 10;

        public int getMaxMessages() { return maxMessages; }
        public void setMaxMessages(int maxMessages) { this.maxMessages = maxMessages; }
        public int getWindowSeconds() { return windowSeconds; }
        public void setWindowSeconds(int windowSeconds) { this.windowSeconds = windowSeconds; }
    }

    public static class Push {
        private String vapidPublicKey = "";
        private String vapidPrivateKey = "";
        private String subject = "mailto:admin@krikbuzz.live";

        public String getVapidPublicKey() { return vapidPublicKey; }
        public void setVapidPublicKey(String vapidPublicKey) { this.vapidPublicKey = vapidPublicKey; }
        public String getVapidPrivateKey() { return vapidPrivateKey; }
        public void setVapidPrivateKey(String vapidPrivateKey) { this.vapidPrivateKey = vapidPrivateKey; }
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
    }

    public String getInstanceId() { return instanceId; }
    public void setInstanceId(String instanceId) { this.instanceId = instanceId; }
    public String getCorsOrigin() { return corsOrigin; }
    public void setCorsOrigin(String corsOrigin) { this.corsOrigin = corsOrigin; }
    public Jwt getJwt() { return jwt; }
    public void setJwt(Jwt jwt) { this.jwt = jwt; }
    public Admin getAdmin() { return admin; }
    public void setAdmin(Admin admin) { this.admin = admin; }
    public Simulator getSimulator() { return simulator; }
    public void setSimulator(Simulator simulator) { this.simulator = simulator; }
    public Redis getRedis() { return redis; }
    public void setRedis(Redis redis) { this.redis = redis; }
    public Ai getAi() { return ai; }
    public void setAi(Ai ai) { this.ai = ai; }
    public Chat getChat() { return chat; }
    public void setChat(Chat chat) { this.chat = chat; }
    public Push getPush() { return push; }
    public void setPush(Push push) { this.push = push; }
}
