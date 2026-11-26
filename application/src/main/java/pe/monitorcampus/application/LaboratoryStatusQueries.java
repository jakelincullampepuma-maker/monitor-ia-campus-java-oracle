package pe.monitorcampus.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Internal, read-only laboratory port. No engines, academic identity, Oracle or HTTP types. */
@FunctionalInterface
public interface LaboratoryStatusQueries {
    List<Status> statuses();

    enum Component { YUNET, EMOSCAN, YOLOX_S, VOICE, FIGURES }
    enum State { NOT_LOADED, READY, UNAVAILABLE, CLOSED }
    enum Issue { MISSING_RESOURCE, INVALID_RESOURCE, INVALID_CONFIGURATION, ENGINE_UNAVAILABLE, INFERENCE_ERROR, CLOSE_ERROR }
    record Status(Component component, State state, Optional<Issue> issue, ModelAvailability availability) {
        public Status {
            Objects.requireNonNull(component); Objects.requireNonNull(state);
            Objects.requireNonNull(issue); Objects.requireNonNull(availability);
        }
    }
}
