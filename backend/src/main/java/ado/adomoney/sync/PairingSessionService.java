package ado.adomoney.sync;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PairingSessionService {

    private static final Duration PAIRING_TTL = Duration.ofMinutes(5);

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, Instant> sessions = new ConcurrentHashMap<>();

    public Session create() {
        purgeExpired();
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = Instant.now().plus(PAIRING_TTL);
        sessions.put(token, expiresAt);
        return new Session(token, expiresAt.toString());
    }

    public void consume(String token) {
        if (token == null) {
            throw new IllegalArgumentException("El token de emparejamiento es obligatorio");
        }
        Instant expiresAt = sessions.remove(token);
        if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("El emparejamiento expiró o ya fue utilizado; genera un nuevo QR");
        }
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        sessions.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
    }

    public record Session(String token, String expiresAt) {
    }
}
