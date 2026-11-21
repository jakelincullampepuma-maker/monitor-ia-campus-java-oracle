package pe.monitorcampus.application.identity;

import java.util.Optional;

/**
 * Request-scoped result from a real, separately reviewed provider adapter. It must verify
 * credentials before returning metadata, reject unverified input and never trust client IDs.
 * No production implementation or Spring registration exists. Empty means unauthenticated.
 */
@FunctionalInterface
public interface VerifiedSessionSource {
    Optional<VerifiedSession> current();
}
