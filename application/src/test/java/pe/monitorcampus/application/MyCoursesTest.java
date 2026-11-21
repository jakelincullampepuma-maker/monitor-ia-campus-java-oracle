package pe.monitorcampus.application;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;

/** In-memory unit fixtures only; no authentication implementation or Oracle connection. */
class MyCoursesTest {
    @Test void trustedIdentityIsBoundAndLookaheadProducesAnImmutablePage() {
        var fixture = new Fixture();
        fixture.rows = new ArrayList<>(List.of(course(10), course(20), course(30)));
        var page = fixture.useCase().execute(new CoursePageRequest(0, 2, null));
        assertEquals(71, fixture.requestedActor);
        assertEquals(List.of(10L, 20L), page.items().stream().map(CourseQueries.Course::id).toList());
        assertEquals(20L, page.nextAfterId());
        assertTrue(page.hasNext());
        fixture.rows.clear();
        assertEquals(2, page.items().size());
        assertThrows(UnsupportedOperationException.class, () -> page.items().clear());
        assertEquals(0, fixture.unboundedCalls);
    }

    @Test void authorizedEmptyPageHasNoInventedCursorOrCourses() {
        var fixture = new Fixture();
        var page = fixture.useCase().execute(new CoursePageRequest(100, 20, null));
        assertTrue(page.items().isEmpty());
        assertFalse(page.hasNext());
        assertNull(page.nextAfterId());
        assertEquals(1, fixture.pageCalls);
    }

    @Test void missingAuthenticationDoesNotQueryAnyRepository() {
        var fixture = new Fixture();
        fixture.identity = OptionalLong.empty();
        assertThrows(MyCourses.AuthenticationRequired.class,
            () -> fixture.useCase().execute(new CoursePageRequest(0, 20, null)));
        assertEquals(0, fixture.actorCalls);
        assertEquals(0, fixture.pageCalls);
    }

    @Test void inactiveUnknownOrUnauthorizedActorNeverQueriesCourses() {
        for (var actor : List.of(Optional.<CourseAccess.Actor>empty(),
            Optional.of(new CourseAccess.Actor(71, CampusRole.estudiante, false)),
            Optional.of(new CourseAccess.Actor(71, CampusRole.profesor, false)),
            Optional.of(new CourseAccess.Actor(71, CampusRole.admin, true)),
            Optional.of(new CourseAccess.Actor(71, null, true)),
            Optional.of(new CourseAccess.Actor(72, CampusRole.profesor, true)))) {
            var fixture = new Fixture(); fixture.actor = actor;
            assertThrows(CourseAccess.Denied.class,
                () -> fixture.useCase().execute(new CoursePageRequest(0, 20, null)));
            assertEquals(0, fixture.pageCalls);
        }
    }

    @Test void limitsAndCursorAreValidatedBeforeAnyQuery() {
        for (int limit : new int[]{Integer.MIN_VALUE, -1, 0, 101, Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> new CoursePageRequest(0, limit, null));
        assertThrows(IllegalArgumentException.class, () -> new CoursePageRequest(-1, 20, null));
        assertEquals(2, new CoursePageRequest(0, 1, null).fetchLimit());
        assertEquals(101, new CoursePageRequest(Long.MAX_VALUE, 100, true).fetchLimit());
    }

    @Test void unorderedDuplicateBeforeCursorOrOversizedRepositoryResultsFailClosed() {
        for (var rows : List.of(List.of(course(20), course(10)), List.of(course(10), course(10)),
            List.of(course(1)), List.of(course(10), course(20), course(30), course(40)))) {
            var fixture = new Fixture(); fixture.rows = rows;
            assertThrows(IllegalStateException.class,
                () -> fixture.useCase().execute(new CoursePageRequest(5, 2, null)));
        }
    }

    @Test void activeFilterAndMaximumPageStayBounded() {
        var fixture = new Fixture();
        fixture.rows = List.of(new CourseQueries.Course(10, "OFFLINE", "Offline", false));
        assertFalse(fixture.useCase().execute(new CoursePageRequest(0, 100, false)).items().getFirst().activo());
        assertEquals(Boolean.FALSE, fixture.request.activo());
        assertThrows(IllegalStateException.class,
            () -> fixture.useCase().execute(new CoursePageRequest(0, 100, true)));
    }

    @Test void studentRequestsUseTheirOwnTrustedIdentityWithoutSharingCourses() {
        assertIdentityIsolation(CampusRole.estudiante);
    }

    @Test void professorRequestsUseTheirOwnTrustedIdentityWithoutSharingCourses() {
        assertIdentityIsolation(CampusRole.profesor);
    }

    @Test void nonPositiveIdentitiesNeverReachRepositories() {
        for (long id : new long[]{Long.MIN_VALUE, -1, 0}) {
            var fixture = new Fixture(); fixture.identity = OptionalLong.of(id);
            assertThrows(MyCourses.AuthenticationRequired.class,
                () -> fixture.useCase().execute(new CoursePageRequest(0, 20, null)));
            assertEquals(0, fixture.actorCalls);
            assertEquals(0, fixture.pageCalls);
        }
    }

    @Test void fullLastPageDoesNotClaimAnAdditionalPage() {
        var fixture = new Fixture(); fixture.rows = List.of(course(10), course(20));
        var page = fixture.useCase().execute(new CoursePageRequest(0, 2, null));
        assertEquals(2, page.items().size());
        assertFalse(page.hasNext());
        assertNull(page.nextAfterId());
    }

    @Test void repositoryFailureIsNotPresentedAsSuccessfulEmptyCourses() {
        var fixture = new Fixture();
        fixture.pageFailure = new IllegalStateException("Offline repository fixture failure");
        assertSame(fixture.pageFailure, assertThrows(IllegalStateException.class,
            () -> fixture.useCase().execute(new CoursePageRequest(0, 20, null))));
        assertEquals(1, fixture.pageCalls);
    }

    private static void assertIdentityIsolation(CampusRole role) {
        var identity = new AtomicLong(71);
        var requestedIds = new ArrayList<Long>();
        var rowsByActor = Map.of(71L, List.of(course(10)), 72L, List.of(course(20)));
        var repository = new PagedCourseQueries() {
            public List<Course> visibleTo(long id, CoursePageRequest page) {
                requestedIds.add(id);
                return rowsByActor.getOrDefault(id, List.of());
            }
            public List<Course> visibleTo(long id) { throw new AssertionError("Unbounded API must not be called"); }
        };
        AcademicActorQueries actors = id -> Optional.of(new CourseAccess.Actor(id, role, true));
        var useCase = new MyCourses(() -> OptionalLong.of(identity.get()), actors, repository);
        var request = new CoursePageRequest(0, 20, null);
        var firstPage = useCase.execute(request);
        identity.set(72);
        var secondPage = useCase.execute(request);
        assertEquals(List.of(course(10)), firstPage.items());
        assertEquals(List.of(course(20)), secondPage.items());
        assertEquals(List.of(71L, 72L), requestedIds);
    }

    private static CourseQueries.Course course(long id) { return new CourseQueries.Course(id, "OFFLINE", "Offline", true); }

    private static final class Fixture implements AcademicActorQueries, PagedCourseQueries {
        OptionalLong identity = OptionalLong.of(71);
        Optional<CourseAccess.Actor> actor = Optional.of(new CourseAccess.Actor(71, CampusRole.estudiante, true));
        List<Course> rows = List.of();
        int actorCalls, pageCalls, unboundedCalls;
        long requestedActor;
        CoursePageRequest request;
        RuntimeException pageFailure;
        MyCourses useCase() { return new MyCourses(() -> identity, this, this); }
        public Optional<CourseAccess.Actor> findByUserId(long id) { actorCalls++; requestedActor = id; return actor; }
        public List<Course> visibleTo(long id, CoursePageRequest page) {
            pageCalls++; requestedActor = id; request = page;
            if (pageFailure != null) throw pageFailure;
            return rows;
        }
        public List<Course> visibleTo(long id) { unboundedCalls++; throw new AssertionError("Unbounded API must not be used for pagination"); }
    }
}
