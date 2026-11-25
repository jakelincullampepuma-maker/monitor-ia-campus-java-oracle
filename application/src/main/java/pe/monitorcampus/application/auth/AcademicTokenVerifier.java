package pe.monitorcampus.application.auth;

import java.time.Instant;
import java.util.Objects;

/** Metadata must come from real signature/claim verification. Construction is not authentication. */
@FunctionalInterface
public interface AcademicTokenVerifier {
    Verified verify(String compact);

    record Verified(long userId, long credentialVersion, Instant issuedAt, Instant expiresAt) {
        public Verified {
            if (userId <= 0 || userId > Integer.MAX_VALUE || credentialVersion <= 0 || credentialVersion > Integer.MAX_VALUE)
                throw new IllegalArgumentException("Invalid verified token metadata");
            Objects.requireNonNull(issuedAt); Objects.requireNonNull(expiresAt);
        }
        public boolean validAt(Instant now) { return !issuedAt.isAfter(now) && expiresAt.isAfter(now); }
        @Override public String toString() { return "VerifiedAcademicToken[redacted]"; }
    }
}
