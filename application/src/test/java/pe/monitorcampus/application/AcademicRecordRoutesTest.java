package pe.monitorcampus.application;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.AcademicAccess;
import pe.monitorcampus.domain.CourseAccess;

/** Route-specific application entry points, without controllers or Oracle. All IDs are synthetic. */
class AcademicRecordRoutesTest {
    private static final AcademicRecordPageRequest PAGE = new AcademicRecordPageRequest(0, 20);

    @Test void selfReadsDeriveStudentTargetFromOneTrustedIdentityReadPerInvocation() {
        var fixture = new Fixture(CampusRole.estudiante);
        fixture.grades.readOwn(10, PAGE);
        assertScope(fixture.scope, 71, 10, 71);
        fixture.attendance.readOwn(10, PAGE);
        assertScope(fixture.scope, 71, 10, 71);
        assertEquals(2, fixture.identityCalls);
        assertEquals(2, fixture.recordCalls);
        fixture.userId = 72;
        fixture.grades.readOwn(10, PAGE);
        assertScope(fixture.scope, 72, 10, 72);
    }

    @Test void professorReadsKeepActorSeparateFromTheSelectedEnrolledStudent() {
        var fixture = new Fixture(CampusRole.profesor);
        fixture.grades.readAssignedStudent(10, 71, PAGE);
        assertScope(fixture.scope, 81, 10, 71);
        fixture.attendance.readAssignedStudent(10, 72, PAGE);
        assertScope(fixture.scope, 81, 10, 72);
        fixture.assigned = false;
        assertThrows(AcademicAccess.Denied.class, () -> fixture.grades.readAssignedStudent(10, 71, PAGE));
        assertThrows(AcademicAccess.Denied.class, () -> fixture.attendance.readAssignedStudent(10, 72, PAGE));
        assertEquals(2, fixture.recordCalls);
    }

    @Test void routeSpecificMethodsDoNotBroadenRolesOrTheExistingInternalAdminPolicy() {
        var student = new Fixture(CampusRole.estudiante);
        assertThrows(AcademicAccess.Denied.class, () -> student.grades.readAssignedStudent(10, 71, PAGE));
        assertThrows(AcademicAccess.Denied.class, () -> student.attendance.readAssignedStudent(10, 71, PAGE));
        assertEquals(0, student.linkCalls);
        for (var role : List.of(CampusRole.profesor, CampusRole.admin)) {
            var fixture = new Fixture(role);
            assertThrows(AcademicAccess.Denied.class, () -> fixture.grades.readOwn(10, PAGE));
            assertThrows(AcademicAccess.Denied.class, () -> fixture.attendance.readOwn(10, PAGE));
            if (role == CampusRole.admin) {
                assertThrows(AcademicAccess.Denied.class, () -> fixture.grades.readAssignedStudent(10, 71, PAGE));
                assertThrows(AcademicAccess.Denied.class, () -> fixture.attendance.readAssignedStudent(10, 71, PAGE));
            }
            assertEquals(0, fixture.linkCalls);
            assertEquals(0, fixture.recordCalls);
        }
    }

    @Test void selfAndAssignedReadsStillRejectMissingEnrollmentAndInvalidTargets() {
        var student = new Fixture(CampusRole.estudiante); student.enrolled = false;
        assertThrows(AcademicAccess.Denied.class, () -> student.grades.readOwn(10, PAGE));
        assertThrows(AcademicAccess.Denied.class, () -> student.attendance.readOwn(10, PAGE));
        var professor = new Fixture(CampusRole.profesor); professor.enrolled = false;
        assertThrows(AcademicAccess.Denied.class, () -> professor.grades.readAssignedStudent(10, 71, PAGE));
        assertThrows(AcademicAccess.Denied.class, () -> professor.attendance.readAssignedStudent(10, 71, PAGE));
        assertThrows(IllegalArgumentException.class, () -> student.grades.readOwn(0, PAGE));
        assertThrows(IllegalArgumentException.class, () -> professor.attendance.readAssignedStudent(10, 0, PAGE));
        assertEquals(0, student.recordCalls + professor.recordCalls);
    }

    private static void assertScope(AcademicReadScope scope, long actor, long course, long student) {
        assertEquals(actor, scope.actorUserId()); assertEquals(course, scope.courseId()); assertEquals(student, scope.studentUserId());
    }

    private static final class Fixture {
        long userId;
        boolean assigned = true, enrolled = true;
        int identityCalls, linkCalls, recordCalls;
        AcademicReadScope scope;
        final ReadGrades grades;
        final ReadAttendance attendance;
        Fixture(CampusRole role) {
            userId = role == CampusRole.estudiante ? 71 : 81;
            var authorizer = new AcademicReadAuthorizer(() -> { identityCalls++; return OptionalLong.of(userId); },
                id -> Optional.of(new CourseAccess.Actor(id, role, true)), (actor, course, student) -> {
                    linkCalls++; return Optional.of(new AcademicRecordAccessQueries.Context(actor, course, student, enrolled, assigned));
                });
            grades = new ReadGrades(authorizer, (authorized, page) -> { scope = authorized; recordCalls++; return List.of(); });
            attendance = new ReadAttendance(authorizer, (authorized, page) -> { scope = authorized; recordCalls++; return List.of(); });
        }
    }
}
