package pe.monitorcampus.web.api;

import java.math.BigDecimal;
import java.util.List;

/** Local ports matching I1 proposals. No URL, HTTP bean or production fixture fallback. */
public interface AcademicRecordsBackend {
    record Grade(long id, long evaluacionId, BigDecimal nota) {}
    enum AttendanceState { PRESENTE, TARDANZA, AUSENTE, TARDE }
    record Attendance(long id, long sesionId, AttendanceState estado) {}
    record Page<T>(List<T> items, int limit, boolean hasNext, Long nextAfterId) {
        public Page { items = List.copyOf(items); }
    }
    Page<Grade> ownGrades(long courseId, AcademicBackend.PageRequest page);
    Page<Attendance> ownAttendance(long courseId, AcademicBackend.PageRequest page);
    /** Target ID does not authorize the actor. I1 must check assignment and enrollment. */
    Page<Grade> assignedStudentGrades(long courseId,long studentUserId,AcademicBackend.PageRequest page);
    Page<Attendance> assignedStudentAttendance(long courseId,long studentUserId,AcademicBackend.PageRequest page);
}
