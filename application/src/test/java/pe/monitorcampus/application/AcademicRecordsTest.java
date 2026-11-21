package pe.monitorcampus.application;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.AcademicAccess;
import pe.monitorcampus.domain.AttendanceStatus;
import pe.monitorcampus.domain.CourseAccess;

/** Synthetic unit fixtures only. No registered accounts, Oracle access, or production adapters. */
class AcademicRecordsTest {
    private static final AcademicRecordPageRequest PAGE = new AcademicRecordPageRequest(0, 20);

    @Test void enrolledStudentReadsOwnGradesWithoutRoundingOrInventingPendingValues() {
        var fixture = new Fixture();
        fixture.gradeRows = List.of(grade(1, 10, 71), new GradeQueries.Grade(2, 102, 10, 71, null));
        var page = fixture.grades().execute(10, 71, PAGE);
        assertEquals(new BigDecimal("18.50"), page.items().getFirst().nota());
        assertNull(page.items().getLast().nota());
        assertFalse(page.hasNext());
        assertEquals(71, fixture.scope.actorUserId());
        assertEquals(71, fixture.scope.studentUserId());
        assertEquals(10, fixture.scope.courseId());
        assertThrows(UnsupportedOperationException.class, () -> page.items().clear());
    }

    @Test void ownAttendanceKeepsAllExistingStatesWithoutBiometricFieldsOrNormalization() {
        var fixture = new Fixture();
        fixture.attendanceRows = List.of(attendance(1, 10, 71, AttendanceStatus.PRESENTE),
            attendance(2, 10, 71, AttendanceStatus.TARDANZA), attendance(3, 10, 71, AttendanceStatus.AUSENTE),
            attendance(4, 10, 71, AttendanceStatus.TARDE));
        var page = fixture.attendance().execute(10, 71, PAGE);
        assertEquals(List.of(AttendanceStatus.values()), page.items().stream().map(AttendanceQueries.Attendance::estado).toList());
        assertFalse(page.hasNext());
        assertThrows(UnsupportedOperationException.class, () -> page.items().clear());
    }

    @Test void anotherStudentTargetIsDeniedBeforeLookingUpItsLinksOrReadingRecords() {
        var fixture = new Fixture();
        assertDeniedBoth(fixture, 72);
        assertEquals(0, fixture.linkCalls);
    }

    @Test void assignedProfessorReadsAnEnrolledStudentWithoutBecomingThatStudent() {
        var fixture = new Fixture();
        fixture.identity = OptionalLong.of(81);
        fixture.actor = Optional.of(new CourseAccess.Actor(81, CampusRole.profesor, true));
        fixture.gradeRows = List.of(grade(1, 10, 71));
        fixture.attendanceRows = List.of(attendance(1, 10, 71, AttendanceStatus.PRESENTE));
        assertEquals(1, fixture.grades().execute(10, 71, PAGE).items().size());
        assertEquals(1, fixture.attendance().execute(10, 71, PAGE).items().size());
        assertEquals(81, fixture.scope.actorUserId());
        assertEquals(71, fixture.scope.studentUserId());
    }

    @Test void professorWithoutCourseAssignmentIsDeniedForBothKindsOfRecord() {
        var fixture = new Fixture();
        fixture.identity = OptionalLong.of(81);
        fixture.actor = Optional.of(new CourseAccess.Actor(81, CampusRole.profesor, true));
        fixture.assigned = false;
        assertDeniedBoth(fixture, 71);
    }

    @Test void missingEnrollmentOrMissingScopeIsDeniedRatherThanReturnedAsEmptySuccess() {
        var fixture = new Fixture(); fixture.enrolled = false;
        assertDeniedBoth(fixture, 71);
        fixture.enrolled = true; fixture.missingContext = true;
        assertDeniedBoth(fixture, 71);
    }

    @Test void absentOrInvalidIdentityNeverReachesAcademicRepositories() {
        for (var identity : new OptionalLong[]{null, OptionalLong.empty(), OptionalLong.of(0), OptionalLong.of(-1)}) {
            var fixture = new Fixture(); fixture.identity = identity;
            assertThrows(AcademicAuthenticationRequired.class, () -> fixture.grades().execute(10, 71, PAGE));
            assertThrows(AcademicAuthenticationRequired.class, () -> fixture.attendance().execute(10, 71, PAGE));
            assertEquals(0, fixture.actorCalls);
            assertEquals(0, fixture.linkCalls);
            assertEquals(0, fixture.recordCalls);
        }
    }

    @Test void inactiveMissingUnknownOrMismatchedActorIsDeniedBeforeScopeResolution() {
        for (var actor : List.of(Optional.<CourseAccess.Actor>empty(),
            Optional.of(new CourseAccess.Actor(71, CampusRole.estudiante, false)),
            Optional.of(new CourseAccess.Actor(71, CampusRole.profesor, false)),
            Optional.of(new CourseAccess.Actor(71, CampusRole.admin, false)),
            Optional.of(new CourseAccess.Actor(71, null, true)),
            Optional.of(new CourseAccess.Actor(72, CampusRole.estudiante, true)))) {
            var fixture = new Fixture(); fixture.actor = actor;
            assertDeniedBoth(fixture, 71);
            assertEquals(0, fixture.linkCalls);
        }
    }

    @Test void mismatchedRepositoryContextCannotAuthorizeAnotherActorStudentOrCourse() {
        for (var context : List.of(new AcademicRecordAccessQueries.Context(72, 10, 71, true, true),
            new AcademicRecordAccessQueries.Context(71, 11, 71, true, true),
            new AcademicRecordAccessQueries.Context(71, 10, 72, true, true))) {
            var fixture = new Fixture(); fixture.overrideContext = context;
            assertDeniedBoth(fixture, 71);
        }
    }

    @Test void existingAdminReadRuleStillRequiresAnActiveActorAndAnEnrolledTarget() {
        var fixture = new Fixture();
        fixture.identity = OptionalLong.of(81);
        fixture.actor = Optional.of(new CourseAccess.Actor(81, CampusRole.admin, true));
        fixture.assigned = false;
        assertTrue(fixture.grades().execute(10, 71, PAGE).items().isEmpty());
        assertTrue(fixture.attendance().execute(10, 71, PAGE).items().isEmpty());
        fixture.enrolled = false;
        int completed = fixture.recordCalls;
        assertThrows(AcademicAccess.Denied.class, () -> fixture.grades().execute(10, 71, PAGE));
        assertThrows(AcademicAccess.Denied.class, () -> fixture.attendance().execute(10, 71, PAGE));
        assertEquals(completed, fixture.recordCalls);
    }

    @Test void recordPagesUseBoundedLookaheadAndDoNotInventAContinuationOnTheLastPage() {
        var fixture = new Fixture();
        var firstPage = new AcademicRecordPageRequest(0, 1);
        fixture.gradeRows = List.of(grade(1, 10, 71), grade(2, 10, 71));
        fixture.attendanceRows = List.of(attendance(1, 10, 71, AttendanceStatus.PRESENTE),
            attendance(2, 10, 71, AttendanceStatus.PRESENTE));
        assertEquals(1L, fixture.grades().execute(10, 71, firstPage).nextAfterId());
        assertEquals(1L, fixture.attendance().execute(10, 71, firstPage).nextAfterId());
        assertEquals(2, fixture.request.fetchLimit());
        fixture.gradeRows = List.of(grade(2, 10, 71));
        fixture.attendanceRows = List.of(attendance(2, 10, 71, AttendanceStatus.PRESENTE));
        var lastPage = new AcademicRecordPageRequest(1, 1);
        assertFalse(fixture.grades().execute(10, 71, lastPage).hasNext());
        assertFalse(fixture.attendance().execute(10, 71, lastPage).hasNext());
        fixture.gradeRows = List.of(); fixture.attendanceRows = List.of();
        assertNull(fixture.grades().execute(10, 71, lastPage).nextAfterId());
        assertNull(fixture.attendance().execute(10, 71, lastPage).nextAfterId());
    }

    @Test void rowsOutsideStudentOrCourseScopeAreRejectedIncludingLookahead() {
        for (long[] target : List.of(new long[]{11, 71}, new long[]{10, 72})) {
            var fixture = new Fixture();
            fixture.gradeRows = List.of(grade(1, 10, 71), grade(2, target[0], target[1]));
            fixture.attendanceRows = List.of(attendance(1, 10, 71, AttendanceStatus.PRESENTE),
                attendance(2, target[0], target[1], AttendanceStatus.PRESENTE));
            var page = new AcademicRecordPageRequest(0, 1);
            assertThrows(IllegalStateException.class, () -> fixture.grades().execute(10, 71, page));
            assertThrows(IllegalStateException.class, () -> fixture.attendance().execute(10, 71, page));
        }
    }

    @Test void duplicateUnorderedBeforeCursorAndOversizedRowsFailClosed() {
        for (var ids : List.of(List.of(2L, 2L), List.of(3L, 2L), List.of(1L), List.of(2L, 3L, 4L, 5L))) {
            var fixture = new Fixture();
            fixture.gradeRows = ids.stream().map(id -> grade(id, 10, 71)).toList();
            fixture.attendanceRows = ids.stream().map(id -> attendance(id, 10, 71, AttendanceStatus.PRESENTE)).toList();
            var page = new AcademicRecordPageRequest(1, 2);
            assertThrows(IllegalStateException.class, () -> fixture.grades().execute(10, 71, page));
            assertThrows(IllegalStateException.class, () -> fixture.attendance().execute(10, 71, page));
        }
    }

    @Test void invalidTargetsPagesAndRowsAreRejectedWithoutTransformingValues() {
        var fixture = new Fixture();
        for (int limit : new int[]{-1, 0, 101, Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> new AcademicRecordPageRequest(0, limit));
        assertThrows(IllegalArgumentException.class, () -> new AcademicRecordPageRequest(-1, 20));
        assertEquals(101, new AcademicRecordPageRequest(Long.MAX_VALUE, 100).fetchLimit());
        assertThrows(IllegalArgumentException.class, () -> fixture.grades().execute(0, 71, PAGE));
        assertThrows(IllegalArgumentException.class, () -> fixture.attendance().execute(10, 0, PAGE));
        assertEquals(0, fixture.actorCalls);
        for (String value : List.of("-0.01", "20.01", "1.001"))
            assertThrows(IllegalArgumentException.class, () -> new GradeQueries.Grade(1, 1, 10, 71, new BigDecimal(value)));
        assertThrows(IllegalArgumentException.class, () -> new GradeQueries.Grade(0, 1, 10, 71, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new AttendanceQueries.Attendance(1, 1, 10, 71, null));
        assertThrows(IllegalArgumentException.class, () -> AttendanceStatus.valueOf("UNKNOWN"));
    }

    @Test void failuresFromAuthorizationAndRecordsAreNotConvertedToEmptySuccess() {
        var fixture = new Fixture();
        var failure = new IllegalStateException("Offline fixture failure");
        fixture.linkFailure = failure;
        assertSame(failure, assertThrows(IllegalStateException.class, () -> fixture.grades().execute(10, 71, PAGE)));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> fixture.attendance().execute(10, 71, PAGE)));
        assertEquals(0, fixture.recordCalls);
        fixture.linkFailure = null; fixture.recordFailure = failure;
        assertSame(failure, assertThrows(IllegalStateException.class, () -> fixture.grades().execute(10, 71, PAGE)));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> fixture.attendance().execute(10, 71, PAGE)));
    }

    @Test void eachCallReadsTheCurrentIdentityAndAccountStateInsteadOfCachingAuthorization() {
        var fixture = new Fixture();
        var grades = fixture.grades(); var attendance = fixture.attendance();
        grades.execute(10, 71, PAGE);
        fixture.identity = OptionalLong.of(72);
        fixture.actor = Optional.of(new CourseAccess.Actor(72, CampusRole.estudiante, true));
        attendance.execute(10, 72, PAGE);
        assertEquals(72, fixture.scope.actorUserId());
        assertEquals(72, fixture.scope.studentUserId());
        fixture.actor = Optional.of(new CourseAccess.Actor(72, CampusRole.estudiante, false));
        assertThrows(AcademicAccess.Denied.class, () -> grades.execute(10, 72, PAGE));
        assertThrows(AcademicAccess.Denied.class, () -> attendance.execute(10, 72, PAGE));
        assertEquals(2, fixture.recordCalls);
    }

    private static void assertDeniedBoth(Fixture fixture, long targetStudent) {
        assertThrows(AcademicAccess.Denied.class, () -> fixture.grades().execute(10, targetStudent, PAGE));
        assertThrows(AcademicAccess.Denied.class, () -> fixture.attendance().execute(10, targetStudent, PAGE));
        assertEquals(0, fixture.recordCalls);
    }

    private static GradeQueries.Grade grade(long id, long course, long student) {
        return new GradeQueries.Grade(id, id + 100, course, student, new BigDecimal("18.50"));
    }

    private static AttendanceQueries.Attendance attendance(long id, long course, long student, AttendanceStatus status) {
        return new AttendanceQueries.Attendance(id, id + 100, course, student, status);
    }

    private static final class Fixture {
        OptionalLong identity = OptionalLong.of(71);
        Optional<CourseAccess.Actor> actor = Optional.of(new CourseAccess.Actor(71, CampusRole.estudiante, true));
        boolean enrolled = true, assigned = true, missingContext;
        int actorCalls, linkCalls, recordCalls;
        RuntimeException linkFailure, recordFailure;
        AcademicRecordAccessQueries.Context overrideContext;
        AcademicReadScope scope;
        AcademicRecordPageRequest request;
        List<GradeQueries.Grade> gradeRows = List.of();
        List<AttendanceQueries.Attendance> attendanceRows = List.of();

        AcademicReadAuthorizer authorizer() {
            return new AcademicReadAuthorizer(() -> identity, id -> { actorCalls++; return actor; }, (id, course, student) -> {
                linkCalls++;
                if (linkFailure != null) throw linkFailure;
                if (missingContext) return Optional.empty();
                return Optional.ofNullable(overrideContext != null ? overrideContext
                    : new AcademicRecordAccessQueries.Context(id, course, student, enrolled, assigned));
            });
        }
        void recordRead(AcademicReadScope value, AcademicRecordPageRequest page) {
            recordCalls++; scope = value; request = page;
            if (recordFailure != null) throw recordFailure;
        }
        ReadGrades grades() { return new ReadGrades(authorizer(), (scope, page) -> { recordRead(scope, page); return gradeRows; }); }
        ReadAttendance attendance() { return new ReadAttendance(authorizer(), (scope, page) -> { recordRead(scope, page); return attendanceRows; }); }
    }
}
