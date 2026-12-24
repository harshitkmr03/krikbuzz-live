package com.krikbuzz.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.ball.Ball;
import com.krikbuzz.config.AppProperties;
import jakarta.annotation.PostConstruct;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.Subscription;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.spec.ECNamedCurveParameterSpec;
import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.*;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Web Push notification sender for wickets (Bonus feature).
 * Uses VAPID keys from environment (or generates ephemeral EC P-256 keys for local dev).
 */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);

    private final PushSubscriptionRepository repository;
    private final AppProperties props;
    private final ObjectMapper objectMapper;

    private String publicKey;
    private String privateKey;
    private nl.martijndwars.webpush.PushService webPushClient;

    public PushService(PushSubscriptionRepository repository,
                       AppProperties props,
                       ObjectMapper objectMapper) {
        this.repository = repository;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() {
        try {
            if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                Security.addProvider(new BouncyCastleProvider());
            }

            String envPub = props.getPush().getVapidPublicKey();
            String envPriv = props.getPush().getVapidPrivateKey();

            if (envPub != null && !envPub.isBlank() && envPriv != null && !envPriv.isBlank()) {
                this.publicKey = envPub.trim();
                this.privateKey = envPriv.trim();
            } else {
                // Generate valid ephemeral P-256 VAPID keys for zero-config dev/demo runs
                ECNamedCurveParameterSpec spec = ECNamedCurveTable.getParameterSpec("prime256v1");
                KeyPairGenerator kpg = KeyPairGenerator.getInstance("ECDH", "BC");
                kpg.initialize(spec);
                KeyPair kp = kpg.generateKeyPair();
                byte[] pubBytes = ((ECPublicKey) kp.getPublic()).getQ().getEncoded(false);
                byte[] privBytes = ((ECPrivateKey) kp.getPrivate()).getD().toByteArray();
                this.publicKey = Base64.getUrlEncoder().withoutPadding().encodeToString(pubBytes);
                this.privateKey = Base64.getUrlEncoder().withoutPadding().encodeToString(privBytes);
                log.info("Generated ephemeral VAPID keys for Web Push wicket alerts.");
            }

            this.webPushClient = new nl.martijndwars.webpush.PushService(
                    this.publicKey, this.privateKey, props.getPush().getSubject()
            );
        } catch (Exception ex) {
            log.warn("Web Push initialization skipped: {}", ex.getMessage());
        }
    }

    public String getPublicKey() {
        return publicKey != null ? publicKey : "";
    }

    @Transactional
    public void subscribe(String userId, String matchId, String endpoint, String p256dh, String auth) {
        if (repository.findByEndpoint(endpoint).isEmpty()) {
            repository.save(new PushSubscription(userId, matchId, endpoint, p256dh, auth));
        }
    }

    @Transactional
    public void unsubscribe(String endpoint) {
        repository.deleteByEndpoint(endpoint);
    }

    @Async("pushExecutor")
    public void notifyWicketAsync(Ball ball) {
        if (webPushClient == null || !ball.isWicket()) {
            return;
        }
        List<PushSubscription> subs = repository.findByMatchId(ball.getMatchId());
        if (subs.isEmpty()) {
            return;
        }
        try {
            String dismissed = ball.getDismissedBatter() != null ? ball.getDismissedBatter() : ball.getBatter();
            String payload = objectMapper.writeValueAsString(Map.of(
                    "title", "WICKET! " + ball.getBattingTeam() + " " + ball.getTeamScore() + "/" + ball.getTeamWickets(),
                    "body", dismissed + " is out (" + (ball.getWicketType() != null ? ball.getWicketType() : "wicket")
                            + ") off " + ball.getBowler() + " at " + ball.getOversText() + " ov!",
                    "matchId", ball.getMatchId(),
                    "seq", ball.getSeq()
            ));

            for (PushSubscription s : subs) {
                try {
                    Subscription sub = new Subscription(s.getEndpoint(), new Subscription.Keys(s.getP256dh(), s.getAuth()));
                    webPushClient.send(new Notification(sub, payload));
                } catch (Exception ex) {
                    log.debug("Removing stale push subscription {}: {}", s.getId(), ex.getMessage());
                    repository.delete(s);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to send wicket push notifications: {}", ex.getMessage());
        }
    }
}
