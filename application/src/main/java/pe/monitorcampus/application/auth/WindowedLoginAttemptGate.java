package pe.monitorcampus.application.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Policy only; no local-memory production fallback. Every attempt consumes all three budgets. */
public final class WindowedLoginAttemptGate implements LoginAttemptGate {
    public enum Scope { GLOBAL, SOURCE, IDENTIFIER }
    public record Bucket(Scope scope, String key, long window, int maximum) {
        @Override public String toString() { return "LoginBudget[redacted]"; }
    }
    @FunctionalInterface public interface AtomicStore {
        /** Atomically reserve one in ALL buckets, or none. Enforce expiry, bounded storage and concurrency. */
        boolean reserveAll(List<Bucket> buckets, Instant expiresAt);
    }
    public record Limits(int global, int source, int identifier, Duration window) {
        public Limits {
            Objects.requireNonNull(window);
            if (global < 1 || source < 1 || identifier < 1 || window.isZero() || window.isNegative()
                || window.getNano() != 0 || window.toSeconds() > 3600)
                throw new IllegalArgumentException("Invalid explicit login budgets");
        }
    }
    private final AtomicStore store;
    private final Clock clock;
    private final Limits limits;
    public WindowedLoginAttemptGate(AtomicStore store, Clock clock, Limits limits) {
        this.store = Objects.requireNonNull(store); this.clock = Objects.requireNonNull(clock);
        this.limits = Objects.requireNonNull(limits);
    }
    @Override public Decision reserve(String identifier, String trustedSourceKey) {
        Objects.requireNonNull(identifier); Objects.requireNonNull(trustedSourceKey);
        long seconds = limits.window().toSeconds();
        long start = Math.floorDiv(clock.instant().getEpochSecond(), seconds) * seconds;
        Instant end = Instant.ofEpochSecond(Math.addExact(start, seconds));
        var buckets = List.of(new Bucket(Scope.GLOBAL, "global", start, limits.global()),
            new Bucket(Scope.SOURCE, trustedSourceKey, start, limits.source()),
            new Bucket(Scope.IDENTIFIER, identifier, start, limits.identifier()));
        boolean allowed = store.reserveAll(buckets, end);
        if (!end.isAfter(clock.instant()))
            throw new pe.monitorcampus.application.identity.AcademicIdentityUnavailable();
        return new Decision(allowed, allowed ? 0 : (int) Math.max(1, Math.min(3600,
            end.getEpochSecond() - clock.instant().getEpochSecond())));
    }
}
