package pe.monitorcampus.application;

import java.util.Optional;
import pe.monitorcampus.domain.CourseAccess;

/** Read-only authorization attributes for an already authenticated server-side identity. */
public interface AcademicActorQueries {
    Optional<CourseAccess.Actor> findByUserId(long authenticatedUserId);
}
