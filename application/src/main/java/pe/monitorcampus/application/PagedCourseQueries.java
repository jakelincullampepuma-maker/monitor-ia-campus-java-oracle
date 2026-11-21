package pe.monitorcampus.application;

import java.util.List;

/** Additive bounded variant; the original CourseQueries.visibleTo(long) contract is unchanged. */
public interface PagedCourseQueries extends CourseQueries {
    /** At most page.fetchLimit() rows, ordered by unique ID ascending, after page.afterId(). */
    List<Course> visibleTo(long authenticatedUserId, CoursePageRequest page);
}
