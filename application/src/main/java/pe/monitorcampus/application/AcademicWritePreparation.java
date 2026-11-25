package pe.monitorcampus.application;

import java.math.BigDecimal;
import java.util.Objects;
import pe.monitorcampus.domain.AcademicAccess;
import pe.monitorcampus.domain.AttendanceStatus;

/**
 * Review-only teacher write plans, not an authorization capability or executable command.
 * No writer port, transaction, bean or HTTP endpoint exists. Audit, concurrency, publication changes,
 * administrative access and write permissions require a separate team/DBA approval.
 */
public final class AcademicWritePreparation {
    private final AcademicReadAuthorizer authorization;
    private final AcademicWriteTargetQueries targets;
    public AcademicWritePreparation(AcademicReadAuthorizer authorization,AcademicWriteTargetQueries targets) {
        this.authorization=Objects.requireNonNull(authorization); this.targets=Objects.requireNonNull(targets);
    }
    public GradePlan prepareGrade(GradeChange change) {
        Objects.requireNonNull(change);
        var scope=authorization.assignedStudentGrades(change.courseId(),change.studentUserId());
        if (!targets.evaluationBelongsToCourse(change.evaluacionId(),scope.courseId())) throw new AcademicAccess.Denied();
        return new GradePlan(scope.actorUserId(),change);
    }
    public AttendancePlan prepareAttendance(AttendanceChange change) {
        Objects.requireNonNull(change);
        var scope=authorization.assignedStudentAttendance(change.courseId(),change.studentUserId());
        if (!targets.sessionBelongsToCourse(change.sesionId(),scope.courseId())) throw new AcademicAccess.Denied();
        return new AttendancePlan(scope.actorUserId(),change);
    }
    public record GradeChange(long courseId,long studentUserId,long evaluacionId,BigDecimal nota) {
        public GradeChange {
            positive(courseId,studentUserId,evaluacionId);
            if (nota!=null && (nota.compareTo(BigDecimal.ZERO)<0 || nota.compareTo(BigDecimal.valueOf(20))>0 || nota.scale()>2))
                throw new IllegalArgumentException("Invalid proposed grade change");
        }
        @Override public String toString() { return "ProposedGradeChange[redacted,not-executable]"; }
    }
    public record AttendanceChange(long courseId,long studentUserId,long sesionId,AttendanceStatus estado) {
        public AttendanceChange { positive(courseId,studentUserId,sesionId); Objects.requireNonNull(estado); }
        @Override public String toString() { return "ProposedAttendanceChange[redacted,not-executable]"; }
    }
    public record GradePlan(long actorUserId,GradeChange change) {
        @Override public String toString() { return "ProposedGradePlan[redacted,not-executable]"; }
    }
    public record AttendancePlan(long actorUserId,AttendanceChange change) {
        @Override public String toString() { return "ProposedAttendancePlan[redacted,not-executable]"; }
    }
    private static void positive(long... values) {
        for (long value:values) if (value<=0) throw new IllegalArgumentException("Positive academic target IDs required");
    }
}
