package pe.monitorcampus.backend;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import pe.monitorcampus.application.*;
import pe.monitorcampus.domain.AttendanceStatus;

/** Local proposed HTTP models only. Shared DTOs remain unchanged; no fallback to unpublished grades. */
public final class AcademicRecordsService {
    private final ReadGrades grades;
    private final ReadAttendance attendance;

    public AcademicRecordsService(AcademicReadAuthorizer authorizer,PublishedGradeQueries publishedGrades,
                                  AttendanceQueries attendance) {
        grades=new ReadGrades(Objects.requireNonNull(authorizer),Objects.requireNonNull(publishedGrades));
        this.attendance=new ReadAttendance(authorizer,Objects.requireNonNull(attendance));
    }
    public Page<Grade> ownGrades(long course,AcademicRecordPageRequest page) {
        return map(grades.readOwn(course,page),row -> new Grade(row.id(),row.evaluationId(),row.nota()));
    }
    public Page<Grade> assignedGrades(long course,long student,AcademicRecordPageRequest page) {
        return map(grades.readAssignedStudent(course,student,page),row -> new Grade(row.id(),row.evaluationId(),row.nota()));
    }
    public Page<Attendance> ownAttendance(long course,AcademicRecordPageRequest page) {
        return map(attendance.readOwn(course,page),row -> new Attendance(row.id(),row.sessionId(),row.estado()));
    }
    public Page<Attendance> assignedAttendance(long course,long student,AcademicRecordPageRequest page) {
        return map(attendance.readAssignedStudent(course,student,page),row -> new Attendance(row.id(),row.sessionId(),row.estado()));
    }
    private static <T,R> Page<R> map(AcademicRecordPage<T> page,Function<T,R> mapping) {
        return new Page<>(page.items().stream().map(mapping).toList(),page.limit(),page.hasNext(),page.nextAfterId());
    }
    public record Grade(long id,long evaluacionId,BigDecimal nota) {
        @Override public String toString() { return "GradeResponse[redacted]"; }
    }
    public record Attendance(long id,long sesionId,AttendanceStatus estado) {
        @Override public String toString() { return "AttendanceResponse[redacted]"; }
    }
    public record Page<T>(List<T> items,int limit,boolean hasNext,Long nextAfterId) {
        public Page { items=List.copyOf(items); }
        @Override public String toString() { return "AcademicPage[redacted]"; }
    }
}
