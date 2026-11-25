package pe.monitorcampus.application;

/** Proposed read-only relationship port. No Oracle projection or implementation is presumed approved. */
public interface AcademicWriteTargetQueries {
    boolean evaluationBelongsToCourse(long evaluationId,long courseId);
    boolean sessionBelongsToCourse(long sessionId,long courseId);
}
