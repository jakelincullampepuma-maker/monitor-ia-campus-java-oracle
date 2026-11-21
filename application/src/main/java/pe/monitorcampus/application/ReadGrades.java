package pe.monitorcampus.application;

import java.util.Objects;

/** Internal read service only. No bean, endpoint, JDBC implementation, averaging, or grade writes. */
public final class ReadGrades {
    private final AcademicReadAuthorizer authorization;
    private final GradeQueries grades;

    public ReadGrades(AcademicReadAuthorizer authorization, GradeQueries grades) {
        this.authorization = Objects.requireNonNull(authorization);
        this.grades = Objects.requireNonNull(grades);
    }

    /** studentUserId selects a target; the authenticated actor always comes from the identity port. */
    public AcademicRecordPage<GradeQueries.Grade> execute(long courseId, long studentUserId, AcademicRecordPageRequest page) {
        Objects.requireNonNull(page);
        var scope = authorization.grades(courseId, studentUserId);
        return AcademicRecordPage.from(grades.readFor(scope, page), page, GradeQueries.Grade::id,
            row -> row.courseId() == scope.courseId() && row.studentUserId() == scope.studentUserId());
    }
}
