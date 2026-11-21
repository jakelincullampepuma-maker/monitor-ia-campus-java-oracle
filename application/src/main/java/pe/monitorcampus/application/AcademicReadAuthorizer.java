package pe.monitorcampus.application;

import java.util.Objects;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.AcademicAccess;

/** Internal authorization service. No cached actor, request identity, Spring bean, or Oracle calls. */
public final class AcademicReadAuthorizer {
    private final AuthenticatedActorProvider identities;
    private final AcademicActorQueries actors;
    private final AcademicRecordAccessQueries links;

    public AcademicReadAuthorizer(AuthenticatedActorProvider identities, AcademicActorQueries actors,
                                  AcademicRecordAccessQueries links) {
        this.identities = Objects.requireNonNull(identities);
        this.actors = Objects.requireNonNull(actors);
        this.links = Objects.requireNonNull(links);
    }

    AcademicReadScope grades(long courseId, long studentUserId) { return authorize(courseId, studentUserId, null, false); }
    AcademicReadScope attendance(long courseId, long studentUserId) { return authorize(courseId, studentUserId, null, true); }
    AcademicReadScope ownGrades(long courseId) { return authorize(courseId, null, CampusRole.estudiante, false); }
    AcademicReadScope ownAttendance(long courseId) { return authorize(courseId, null, CampusRole.estudiante, true); }
    AcademicReadScope assignedStudentGrades(long courseId, long studentUserId) {
        return authorize(courseId, studentUserId, CampusRole.profesor, false);
    }
    AcademicReadScope assignedStudentAttendance(long courseId, long studentUserId) {
        return authorize(courseId, studentUserId, CampusRole.profesor, true);
    }

    private AcademicReadScope authorize(long courseId, Long targetStudentUserId, CampusRole requiredRole, boolean attendance) {
        if (courseId <= 0 || (targetStudentUserId != null && targetStudentUserId <= 0))
            throw new IllegalArgumentException("Positive academic target IDs are required");
        var identity = identities.authenticatedUserId();
        if (identity == null || identity.isEmpty() || identity.getAsLong() <= 0) throw new AcademicAuthenticationRequired();
        long actorId = identity.getAsLong();
        var actor = actors.findByUserId(actorId).orElseThrow(AcademicAccess.Denied::new);
        if (actor.userId() != actorId || !actor.active() || actor.role() == null
            || (requiredRole != null && actor.role() != requiredRole)) throw new AcademicAccess.Denied();
        long studentUserId = targetStudentUserId == null ? actorId : targetStudentUserId;
        if (actor.role() == CampusRole.estudiante && actorId != studentUserId) throw new AcademicAccess.Denied();
        var context = links.resolve(actorId, courseId, studentUserId).orElseThrow(AcademicAccess.Denied::new);
        if (context.actorUserId() != actorId || context.courseId() != courseId
            || context.studentUserId() != studentUserId || !context.studentEnrolled()) throw new AcademicAccess.Denied();
        boolean assigned = actor.role() == CampusRole.estudiante ? context.studentEnrolled() : context.actorAssignedToCourse();
        boolean allowed = attendance
            ? AcademicAccess.mayReadAttendance(actor.role(), actorId, studentUserId, assigned)
            : AcademicAccess.mayReadGrade(actor.role(), actorId, studentUserId, assigned);
        if (!allowed) throw new AcademicAccess.Denied();
        return new AcademicReadScope(actorId, courseId, studentUserId);
    }
}
