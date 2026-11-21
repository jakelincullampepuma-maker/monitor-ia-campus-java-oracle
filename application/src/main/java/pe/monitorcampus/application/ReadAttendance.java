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
        return read(authorization.attendance(courseId, studentUserId), page);
    }

    /** Student-only entry point: the target is always the verified current user. */
    public AcademicRecordPage<AttendanceQueries.Attendance> readOwn(long courseId, AcademicRecordPageRequest page) {
        Objects.requireNonNull(page);
        return read(authorization.ownAttendance(courseId), page);
    }

    /** Professor-only entry point; no administrative or self-service shortcut is exposed. */
    public AcademicRecordPage<AttendanceQueries.Attendance> readAssignedStudent(long courseId, long studentUserId, AcademicRecordPageRequest page) {
        Objects.requireNonNull(page);
        return read(authorization.assignedStudentAttendance(courseId, studentUserId), page);
    }

    private AcademicRecordPage<AttendanceQueries.Attendance> read(AcademicReadScope scope, AcademicRecordPageRequest page) {
        return AcademicRecordPage.from(attendance.readFor(scope, page), page, AttendanceQueries.Attendance::id,
            row -> row.courseId() == scope.courseId() && row.studentUserId() == scope.studentUserId());
    }
}
