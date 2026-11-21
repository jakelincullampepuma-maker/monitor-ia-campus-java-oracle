package pe.monitorcampus.application.identity;

import java.util.Objects;
import java.util.Optional;

/**
 * Read-only port for an independently approved identity registry. Key: exact (issuer, subject).
 * No auto-provisioning, email matching, client-supplied mapping or Oracle adapter is provided.
 */
@FunctionalInterface
public interface AcademicIdentityLinks {
    Optional<Link> find(ExternalSubject identity);

    record Link(ExternalSubject identity, long userId, boolean enabled) {
        public Link {
            Objects.requireNonNull(identity);
            if (userId <= 0) throw new IllegalArgumentException("Invalid academic identity link");
        }
        @Override public String toString() { return "AcademicIdentityLink[redacted]"; }
    }
}
