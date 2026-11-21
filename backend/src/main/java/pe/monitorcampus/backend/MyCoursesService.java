package pe.monitorcampus.backend;

import java.util.Objects;
import pe.monitorcampus.application.CoursePageRequest;
import pe.monitorcampus.application.MyCourses;
import pe.monitorcampus.contracts.CourseSummaryV1;
import pe.monitorcampus.contracts.MyCoursesPageV1;

/** HTTP application facade. Identity and academic authorization remain in MyCourses. */
public final class MyCoursesService {
    private final MyCourses myCourses;

    public MyCoursesService(MyCourses myCourses) { this.myCourses = Objects.requireNonNull(myCourses); }

    public MyCoursesPageV1 list(CoursePageRequest request) {
        try {
            var page = myCourses.execute(request);
            var items = page.items().stream().map(course -> new CourseSummaryV1(
                course.id(), course.codigo(), course.nombre(), course.activo())).toList();
            return new MyCoursesPageV1(items, page.limit(), page.nextAfterId());
        } catch (IllegalArgumentException invalidInternalData) {
            // Request validation already happened in CoursePageRequest. A repository/DTO failure
            // at this boundary is an internal error, not a malformed client request.
            throw new IllegalStateException("Course service received invalid internal data", invalidInternalData);
        }
    }
}
