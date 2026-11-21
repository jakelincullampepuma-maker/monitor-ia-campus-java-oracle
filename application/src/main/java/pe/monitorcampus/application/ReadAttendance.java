package pe.monitorcampus.application;

import java.util.Objects;

/** Internal read service only. No bean, endpoint, JDBC adapter, biometric dependency, or writes. */
public final class ReadAttendance {
    private final AcademicReadAuthorizer authorization;
    private final AttendanceQueries attendance;

    public ReadAttendance(AcademicReadAuthorizer authorization, AttendanceQueries attendance) {
        this.authorization = Objects.requireNonNull(authorization);
        this.attendance = Objects.requireNonNull(attendance);
    }

    /** Target IDs never establish actor identity or permission. */
    public AcademicRecordPage<AttendanceQueries.Attendance> execute(long courseId, long studentUserId, AcademicRecordPageRequest page) {
        Objects.requireNonNull(page);
        var scope = authorization.attendance(courseId, studentUserId);
        return AcademicRecordPage.from(attendance.readFor(scope, page), page, AttendanceQueries.Attendance::id,
            row -> row.courseId() == scope.courseId() && row.studentUserId() == scope.studentUserId());
    }
}
