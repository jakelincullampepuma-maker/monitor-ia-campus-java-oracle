package pe.monitorcampus.application.auth;

import java.time.Instant;
import java.util.Optional;

/** Live read-only credential status, not a session registry. No production adapter is installed. */
@FunctionalInterface
public interface CredentialStateQueries {
    Optional<State> findByUserId(long userId);

    record State(long userId, long version, boolean enabled, Instant blockedUntil) {
        public State {
            if (userId <= 0 || userId > Integer.MAX_VALUE || version <= 0 || version > Integer.MAX_VALUE)
                throw new IllegalArgumentException("Invalid credential state");
        }
        public boolean usableAt(Instant now) { return enabled && (blockedUntil == null || !blockedUntil.isAfter(now)); }
        @Override public String toString() { return "CredentialState[redacted]"; }
    }
}
