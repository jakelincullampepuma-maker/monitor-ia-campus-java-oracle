package pe.monitorcampus.application;

/** Internal authorized target, not a request DTO. Only application authorization creates it. */
public final class AcademicReadScope {
    private final long actorUserId, courseId, studentUserId;

    AcademicReadScope(long actorUserId, long courseId, long studentUserId) {
        this.actorUserId = actorUserId;
        this.courseId = courseId;
        this.studentUserId = studentUserId;
    }

    public long actorUserId() { return actorUserId; }
    public long courseId() { return courseId; }
    public long studentUserId() { return studentUserId; }
}
