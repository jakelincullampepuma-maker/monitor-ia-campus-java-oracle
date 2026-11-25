package pe.monitorcampus.backend.security;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pe.monitorcampus.application.identity.AcademicIdentityPolicy;

/** Ephemeral material only; never serialized to a file, fixture, log or assertion value. */
public final class AuthTestSupport {
    public static final Instant NOW = Instant.parse("2026-11-22T12:00:00Z");
    public static final KeyPair KEYS = keys();
    public static final AcademicIdentityPolicy POLICY = new AcademicIdentityPolicy(
        "https://identity.example.invalid/academic", "monitor-campus-academic-api", Duration.ofSeconds(300));
    private AuthTestSupport() { }

    public static KeyPair keys() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA"); generator.initialize(3072);
            return generator.generateKeyPair();
        } catch (Exception unavailable) { throw new AssertionError("Ephemeral test key generation failed"); }
    }
    public static Rs256AcademicTokens tokens(Clock clock) {
        return new Rs256AcademicTokens(POLICY, clock, "offline-ephemeral",
            (RSAPrivateKey) KEYS.getPrivate(), Map.of("offline-ephemeral", (RSAPublicKey) KEYS.getPublic()));
    }
    public static char[] password() {
        byte[] bytes = new byte[24]; new SecureRandom().nextBytes(bytes);
        try { return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).toCharArray(); }
        finally { Arrays.fill(bytes, (byte) 0); }
    }
    public static String hash(char[] password) {
        return new BCryptPasswordEncoder(BCryptPasswordEncoder.BCryptVersion.$2B, 12)
            .encode(java.nio.CharBuffer.wrap(password));
    }
    public static final class MutableClock extends Clock {
        public Instant now = NOW;
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
