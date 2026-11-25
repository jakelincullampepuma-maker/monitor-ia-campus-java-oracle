package pe.monitorcampus.backend.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import pe.monitorcampus.application.auth.SharedLoginBudgetBackend;
import pe.monitorcampus.application.auth.WindowedLoginAttemptGate;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;

/** Shared-store adapter with pseudonymous keys. A real atomic backend is mandatory; no bean or fallback. */
public final class SharedLoginAttemptStore implements WindowedLoginAttemptGate.AtomicStore {
    private final SharedLoginBudgetBackend backend;
    private final SecretKey pseudonymKey;
    private final String namespace;
    private final Clock clock;
    public SharedLoginAttemptStore(SharedLoginBudgetBackend backend, SecretKey pseudonymKey, String namespace, Clock clock) {
        try {
            this.backend = Objects.requireNonNull(backend); this.pseudonymKey = Objects.requireNonNull(pseudonymKey);
            this.clock = Objects.requireNonNull(clock); this.namespace = namespace;
            if (namespace == null || !namespace.matches("[A-Za-z0-9_-]{1,32}") || !"HmacSHA256".equals(pseudonymKey.getAlgorithm()))
                throw new AcademicAuthConfigurationException();
            byte[] encoded = pseudonymKey.getEncoded();
            try {
                if (encoded == null || encoded.length < 32) throw new AcademicAuthConfigurationException();
            } finally { if (encoded != null) Arrays.fill(encoded,(byte)0); }
        } catch (RuntimeException invalid) { throw new AcademicAuthConfigurationException(); }
    }
    @Override public boolean reserveAll(List<WindowedLoginAttemptGate.Bucket> buckets, Instant expiresAt) {
        try {
            if (buckets == null || buckets.size() != 3 || expiresAt == null || !expiresAt.isAfter(clock.instant())
                || expiresAt.isAfter(clock.instant().plusSeconds(3600))) throw new AcademicIdentityUnavailable();
            var scopes = new HashSet<WindowedLoginAttemptGate.Scope>();
            long window = buckets.getFirst().window();
            var counters = new java.util.ArrayList<SharedLoginBudgetBackend.Counter>(3);
            for (var bucket : buckets) {
                if (bucket.scope() == null || bucket.key() == null || bucket.key().length() > 128
                    || bucket.maximum() < 1 || bucket.window() != window || !scopes.add(bucket.scope())
                    || window >= expiresAt.getEpochSecond() || expiresAt.getEpochSecond()-window > 3600)
                    throw new AcademicIdentityUnavailable();
                var mac = Mac.getInstance("HmacSHA256"); mac.init(pseudonymKey);
                byte[] digest = mac.doFinal((namespace + "\0" + bucket.scope() + "\0" + bucket.key() + "\0" + window)
                    .getBytes(StandardCharsets.UTF_8));
                try { counters.add(new SharedLoginBudgetBackend.Counter(namespace + ":" +
                    Base64.getUrlEncoder().withoutPadding().encodeToString(digest),bucket.maximum())); }
                finally { Arrays.fill(digest,(byte)0); }
            }
            var reservation = Objects.requireNonNull(backend.reserveAll(List.copyOf(counters),expiresAt));
            if (!expiresAt.equals(reservation.expiresAt()) || !expiresAt.isAfter(clock.instant()))
                throw new AcademicIdentityUnavailable();
            return reservation.allowed();
        } catch (Exception unavailable) { throw new AcademicIdentityUnavailable(); }
    }
    @Override public String toString() { return "SharedLoginAttemptStore[redacted]"; }
}
