package pe.monitorcampus.application.identity;

import java.util.Objects;
import java.util.Optional;

/** Live session/revocation port. No default allow, cache, registry, storage or bean is installed. */
@FunctionalInterface
public interface SessionStateQueries {
    Optional<State> find(ExternalSubject identity, String sessionId);

    record State(ExternalSubject identity, String sessionId, boolean active) {
        public State {
            Objects.requireNonNull(identity);
            ExternalSubject.requireOpaqueValue(sessionId);
        }
        @Override public String toString() { return "AcademicSessionState[redacted]"; }
    }
}
