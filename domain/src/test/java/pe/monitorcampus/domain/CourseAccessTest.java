package pe.monitorcampus.domain;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.contracts.CampusRole;

class CourseAccessTest {
    @Test void onlyActiveStudentOrTeacherMayReadOwnCourses() {
        for (var role : new CampusRole[]{CampusRole.estudiante, CampusRole.profesor})
            assertDoesNotThrow(() -> CourseAccess.requireOwnCourses(new CourseAccess.Actor(11, role, true), 11));
        assertThrows(CourseAccess.Denied.class,
            () -> CourseAccess.requireOwnCourses(new CourseAccess.Actor(11, CampusRole.admin, true), 11));
    }

    @Test void missingInactiveUnknownOrDifferentIdentityIsDenied() {
        assertThrows(CourseAccess.Denied.class, () -> CourseAccess.requireOwnCourses(null, 11));
        assertThrows(CourseAccess.Denied.class,
            () -> CourseAccess.requireOwnCourses(new CourseAccess.Actor(11, CampusRole.estudiante, false), 11));
        assertThrows(CourseAccess.Denied.class,
            () -> CourseAccess.requireOwnCourses(new CourseAccess.Actor(11, null, true), 11));
        assertThrows(CourseAccess.Denied.class,
            () -> CourseAccess.requireOwnCourses(new CourseAccess.Actor(12, CampusRole.profesor, true), 11));
        assertThrows(CourseAccess.Denied.class,
            () -> CourseAccess.requireOwnCourses(new CourseAccess.Actor(0, CampusRole.profesor, true), 0));
    }
}
