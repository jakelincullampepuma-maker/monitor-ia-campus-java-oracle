package pe.monitorcampus.application.identity;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Explicit future configuration; no issuer, audience, lifetime or clock-skew defaults are selected. */
public record AcademicIdentityPolicy(String issuer, String audience, Duration maximumLifetime) {
    public AcademicIdentityPolicy {
        ExternalSubject.requireOpaqueValue(issuer);
        ExternalSubject.requireOpaqueValue(audience);
        Objects.requireNonNull(maximumLifetime);
        if (maximumLifetime.isNegative() || maximumLifetime.isZero())
            throw new IllegalArgumentException("Invalid identity lifetime policy");
    }

    boolean accepts(VerifiedSession session, Instant now) {
        return issuer.equals(session.identity().issuer()) && audience.equals(session.audience())
            && !session.issuedAt().isAfter(now) && !session.notBefore().isAfter(now)
            && session.expiresAt().isAfter(now) && session.expiresAt().isAfter(session.issuedAt())
            && session.expiresAt().isAfter(session.notBefore())
            && Duration.between(session.issuedAt(), session.expiresAt()).compareTo(maximumLifetime) <= 0;
    }
}
