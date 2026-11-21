package pe.monitorcampus.application.identity;

import java.time.Instant;
import java.util.Objects;

/**
 * Output of a future real verifier, not a credential or HTTP DTO. Constructing this value
 * performs no signature/introspection verification and cannot authenticate an HTTP request.
 * No roles, academic IDs, passwords, raw tokens or refresh credentials are transported here.
 */
public record VerifiedSession(ExternalSubject identity, String audience, String sessionId,
                              Instant issuedAt, Instant notBefore, Instant expiresAt) {
    public VerifiedSession {
        Objects.requireNonNull(identity);
        ExternalSubject.requireOpaqueValue(audience);
        ExternalSubject.requireOpaqueValue(sessionId);
        Objects.requireNonNull(issuedAt);
        Objects.requireNonNull(notBefore);
        Objects.requireNonNull(expiresAt);
    }

    @Override public String toString() { return "VerifiedSession[redacted]"; }
}
