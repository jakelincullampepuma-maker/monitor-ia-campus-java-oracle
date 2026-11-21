package pe.monitorcampus.application;

import java.util.Optional;

/**
 * Future read port, without a JDBC implementation or bean. Links must come from server-side
 * academic records, never client booleans or claims. Missing student/enrollment is denied.
 */
@FunctionalInterface
public interface AcademicRecordAccessQueries {
    Optional<Context> resolve(long actorUserId, long courseId, long studentUserId);

    record Context(long actorUserId, long courseId, long studentUserId,
                   boolean studentEnrolled, boolean actorAssignedToCourse) { }
}
