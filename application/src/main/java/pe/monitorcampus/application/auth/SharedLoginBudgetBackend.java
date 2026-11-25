package pe.monitorcampus.application.auth;

import java.time.Instant;
import java.util.List;

/** Infrastructure port, with NO runtime implementation or in-memory production fallback.
 * The future adapter must atomically check/increment all counters or none, enforce server-side
 * expiry and bounded cardinality, and be shared by every application instance. Keys are opaque.
 */
@FunctionalInterface
public interface SharedLoginBudgetBackend {
    Reservation reserveAll(List<Counter> counters, Instant expiresAt);

    record Counter(String key, int maximum) {
        public Counter {
            if (key == null || !key.matches("[A-Za-z0-9_-]{1,32}:[A-Za-z0-9_-]{43}") || maximum < 1)
                throw new IllegalArgumentException("Invalid opaque login budget");
        }
        @Override public String toString() { return "LoginCounter[redacted]"; }
    }
    record Reservation(boolean allowed, Instant expiresAt) {
        public Reservation { java.util.Objects.requireNonNull(expiresAt); }
    }
}
