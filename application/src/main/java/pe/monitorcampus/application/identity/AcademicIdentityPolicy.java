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
        return accepts(session.identity(), session.audience(), session.issuedAt(),
            session.notBefore(), session.expiresAt(), now);
    }

    /** Shared temporal policy for verified JWT metadata; does not assert a persisted session. */
    public boolean accepts(ExternalSubject identity, String tokenAudience, Instant issuedAt,
                           Instant notBefore, Instant expiresAt, Instant now) {
        return identity != null && issuedAt != null && notBefore != null && expiresAt != null && now != null
            && issuer.equals(identity.issuer()) && audience.equals(tokenAudience)
            && !issuedAt.isAfter(now) && !notBefore.isAfter(now)
            && expiresAt.isAfter(now) && expiresAt.isAfter(issuedAt) && expiresAt.isAfter(notBefore)
            && Duration.between(issuedAt, expiresAt).compareTo(maximumLifetime) <= 0;
    }
}
