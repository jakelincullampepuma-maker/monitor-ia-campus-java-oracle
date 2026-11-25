package pe.monitorcampus.application.auth;

import java.util.Objects;
import java.util.Optional;

/** Exact identifier lookup. Never a default user, old-hash fallback, writer or Spring bean. */
@FunctionalInterface
public interface AcademicCredentials {
    Optional<Credential> findByIdentifier(String identifier);

    record Credential(CredentialStateQueries.State state, String bcryptHash) {
        public Credential { Objects.requireNonNull(state); Objects.requireNonNull(bcryptHash); }
        @Override public String toString() { return "AcademicCredential[redacted]"; }
    }
}
