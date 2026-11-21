package pe.monitorcampus.application;

import java.util.List;
import pe.monitorcampus.domain.AttendanceStatus;

/**
 * Future bounded read port with no Oracle adapter. The eventual query must atomically recheck
 * actor state, ownership/assignment and enrollment, and bound rows in SQL. No biometric fields.
 */
@FunctionalInterface
public interface AttendanceQueries {
    List<Attendance> readFor(AcademicReadScope scope, AcademicRecordPageRequest page);

    record Attendance(long id, long sessionId, long courseId, long studentUserId, AttendanceStatus estado) {
        public Attendance {
            if (id <= 0 || sessionId <= 0 || courseId <= 0 || studentUserId <= 0 || estado == null)
                throw new IllegalArgumentException("Invalid internal attendance row");
        }
    }
}
