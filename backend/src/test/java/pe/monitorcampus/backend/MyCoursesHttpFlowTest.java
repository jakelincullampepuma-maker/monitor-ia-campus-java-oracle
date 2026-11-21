package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.monitorcampus.application.*;
import pe.monitorcampus.backend.security.AcademicPrincipal;
import pe.monitorcampus.backend.security.SpringSecurityActorProvider;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Offline HTTP flow through the real controller, facade, identity projection and use case.
 * Identity tokens and repository rows exist only in tests. Standalone MockMvc does not replace
 * the production security chain; MyCoursesSecurityTest separately verifies its closed routes.
 */
class MyCoursesHttpFlowTest {
    private final Fixture fixture = new Fixture();
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MyCoursesController(
        new MyCoursesService(new MyCourses(new SpringSecurityActorProvider(), fixture, fixture))))
        .setControllerAdvice(new AcademicApiExceptionHandler()).build();
    private final JsonMapper json = new JsonMapper();

    @AfterEach void clearIdentity() { SecurityContextHolder.clearContext(); }

    @Test void completeFlowReturnsExactFieldsAndStablePagesWithoutDuplicates() throws Exception {
        authenticate(71);
        var first = response(get("/api/v1/me/cursos").param("limit", "1"), 200);
        assertEquals(4, first.size());
        assertCourse(first.get("items").get(0), 10);
        assertTrue(first.get("hasNext").asBoolean());
        assertEquals(10, first.get("nextAfterId").asLong());
        var second = response(get("/api/v1/me/cursos").param("limit", "1").param("afterId", "10"), 200);
        assertCourse(second.get("items").get(0), 30);
        assertEquals(30, second.get("nextAfterId").asLong());
        var third = response(get("/api/v1/me/cursos").param("limit", "1").param("afterId", "30"), 200);
        assertCourse(third.get("items").get(0), 50);
        assertFalse(third.get("hasNext").asBoolean());
        assertTrue(third.get("nextAfterId").isNull());
        assertEquals(List.of(71L, 71L, 71L), fixture.courseActors);
    }

    @Test void clientHeadersAndCursorsCannotChangeStudentIdentity() throws Exception {
        authenticate(71);
        var own = response(get("/api/v1/me/cursos").header("X-User-Id", "72")
            .param("afterId", "10"), 200);
        assertEquals(2, own.get("items").size());
        assertCourse(own.get("items").get(0), 30);
        assertEquals(List.of(71L), fixture.courseActors);
        error(get("/api/v1/me/cursos").param("userId", "72"), 400);
        assertEquals(1, fixture.courseActors.size());
        authenticate(72);
        var other = response(get("/api/v1/me/cursos"), 200);
        assertEquals(1, other.get("items").size());
        assertCourse(other.get("items").get(0), 20);
    }

    @Test void professorsReceiveOnlyTheirOwnAssignmentsIncludingAnEmptyAssignment() throws Exception {
        authenticate(73);
        var first = response(get("/api/v1/me/cursos"), 200);
        assertEquals(2, first.get("items").size());
        assertCourse(first.get("items").get(0), 20);
        assertCourse(first.get("items").get(1), 40);
        authenticate(74);
        assertCourse(response(get("/api/v1/me/cursos"), 200).get("items").get(0), 60);
        fixture.rows.put(74L, List.of());
        var empty = response(get("/api/v1/me/cursos"), 200);
        assertEquals(0, empty.get("items").size());
        assertFalse(empty.get("hasNext").asBoolean());
        assertTrue(empty.get("nextAfterId").isNull());
    }

    @Test void absentOrUnmappedAuthenticatedPrincipalDoesNotReachRepositories() throws Exception {
        SecurityContextHolder.clearContext();
        error(get("/api/v1/me/cursos"), 401);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "71", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        error(get("/api/v1/me/cursos"), 401);
        assertEquals(0, fixture.actorCalls);
        assertTrue(fixture.courseActors.isEmpty());
    }

    @Test void inactiveMissingUnknownOrUnauthorizedActorIsDeniedBeforeCourseRead() throws Exception {
        authenticate(71);
        for (var actor : List.of(new CourseAccess.Actor(71, CampusRole.estudiante, false),
            new CourseAccess.Actor(71, CampusRole.profesor, false),
            new CourseAccess.Actor(71, CampusRole.admin, true), new CourseAccess.Actor(71, null, true),
            new CourseAccess.Actor(72, CampusRole.estudiante, true))) {
            fixture.actors.put(71L, actor);
            error(get("/api/v1/me/cursos"), 403);
        }
        fixture.actors.remove(71L);
        error(get("/api/v1/me/cursos"), 403);
        assertTrue(fixture.courseActors.isEmpty());
    }

    @Test void actorAndCourseRepositoryFailuresProduceSanitizedUnavailableResponses() throws Exception {
        authenticate(71);
        fixture.actorFailure = new DataAccessResourceFailureException("PRIVATE_SENTINEL SELECT identity");
        error(get("/api/v1/me/cursos"), 503);
        assertTrue(fixture.courseActors.isEmpty());
        fixture.actorFailure = null;
        fixture.courseFailure = new DataAccessResourceFailureException("PRIVATE_SENTINEL SELECT courses");
        error(get("/api/v1/me/cursos"), 503);
        fixture.courseFailure = new RuntimeException("PRIVATE_SENTINEL unexpected failure");
        error(get("/api/v1/me/cursos"), 500);
        fixture.courseFailure = new IllegalArgumentException("PRIVATE_SENTINEL internal repository argument");
        error(get("/api/v1/me/cursos"), 500);
    }

    @Test void malformedRepositoryResultsDoNotLeakOrBecomeSuccessfulPages() throws Exception {
        authenticate(71);
        fixture.overrideRows = List.of(course(10), course(10));
        error(get("/api/v1/me/cursos"), 500);
    }

    @Test void invalidFiltersHaveTheSameErrorShapeAndNeverReadRepositories() throws Exception {
        authenticate(71);
        error(get("/api/v1/me/cursos").param("limit", "101"), 400);
        error(get("/api/v1/me/cursos").param("limit", "1", "2"), 400);
        error(get("/api/v1/me/cursos").param("afterId", "9223372036854775808"), 400);
        error(get("/api/v1/me/cursos").param("activo", "SELECT"), 400);
        assertEquals(0, fixture.actorCalls);
        assertTrue(fixture.courseActors.isEmpty());
    }

    @Test void ambiguousBooleanAliasesAndEmptyOrNonDecimalParametersAreRejected() throws Exception {
        authenticate(71);
        for (String value : List.of("yes", "on", "1", "TRUE", "", " true "))
            error(get("/api/v1/me/cursos").param("activo", value), 400);
        for (String field : List.of("afterId", "limit"))
            for (String value : List.of("", " 1 ", "+1"))
                error(get("/api/v1/me/cursos").param(field, value), 400);
        assertEquals(0, fixture.actorCalls);
    }

    @Test void requestBodiesCannotSupplyAnAcademicIdentityEvenAfterAuthentication() throws Exception {
        authenticate(71);
        error(get("/api/v1/me/cursos").contentType("application/json")
            .content("{\"userId\":72,\"role\":\"admin\"}"), 400);
        error(get("/api/v1/me/cursos").header("Transfer-Encoding", "chunked"), 400);
        assertEquals(0, fixture.actorCalls);
        assertTrue(fixture.courseActors.isEmpty());
    }

    @Test void connectionAndReadTimeoutsReturnSanitized503WithoutRetrying() throws Exception {
        authenticate(71);
        for (var failure : List.of(
            new CannotGetJdbcConnectionException("PRIVATE_SENTINEL connection", new java.sql.SQLRecoverableException("PRIVATE_SENTINEL", "08006", 12170)),
            new QueryTimeoutException("PRIVATE_SENTINEL read timeout", new java.sql.SQLTimeoutException("PRIVATE_SENTINEL")))) {
            fixture.courseFailure = failure;
            int calls = fixture.courseActors.size();
            error(get("/api/v1/me/cursos"), 503);
            assertEquals(calls + 1, fixture.courseActors.size(), "A failing read must not be retried implicitly");
        }
    }

    private static void authenticate(long id) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            new AcademicPrincipal(id), null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    private JsonNode response(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse();
        assertEquals(expectedStatus, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/json"));
        return json.readTree(response.getContentAsString());
    }

    private void error(MockHttpServletRequestBuilder request, int status) throws Exception {
        var body = response(request, status);
        assertEquals(1, body.size());
        assertTrue(body.get("detail").isString());
        for (String internal : List.of("PRIVATE_SENTINEL", "SELECT", "Exception", "stackTrace", "password"))
            assertFalse(body.toString().contains(internal));
    }

    private static void assertCourse(JsonNode item, long id) {
        assertEquals(4, item.size());
        assertEquals(id, item.get("id").asLong());
        assertEquals("OFFLINE", item.get("codigo").asString());
        assertEquals("Offline", item.get("nombre").asString());
        assertTrue(item.get("activo").asBoolean());
    }

    private static CourseQueries.Course course(long id) { return new CourseQueries.Course(id, "OFFLINE", "Offline", true); }

    private static final class Fixture implements AcademicActorQueries, PagedCourseQueries {
        final Map<Long, CourseAccess.Actor> actors = new HashMap<>(Map.of(
            71L, new CourseAccess.Actor(71, CampusRole.estudiante, true),
            72L, new CourseAccess.Actor(72, CampusRole.estudiante, true),
            73L, new CourseAccess.Actor(73, CampusRole.profesor, true),
            74L, new CourseAccess.Actor(74, CampusRole.profesor, true)));
        final Map<Long, List<Course>> rows = new HashMap<>(Map.of(71L, List.of(course(10), course(30), course(50)),
            72L, List.of(course(20)), 73L, List.of(course(20), course(40)), 74L, List.of(course(60))));
        final List<Long> courseActors = new ArrayList<>();
        int actorCalls;
        RuntimeException actorFailure, courseFailure;
        List<Course> overrideRows;

        public Optional<CourseAccess.Actor> findByUserId(long id) {
            actorCalls++;
            if (actorFailure != null) throw actorFailure;
            return Optional.ofNullable(actors.get(id));
        }
        public List<Course> visibleTo(long id, CoursePageRequest page) {
            courseActors.add(id);
            if (courseFailure != null) throw courseFailure;
            if (overrideRows != null) return overrideRows;
            return rows.getOrDefault(id, List.of()).stream().filter(row -> row.id() > page.afterId())
                .filter(row -> page.activo() == null || row.activo() == page.activo())
                .sorted(Comparator.comparingLong(Course::id)).limit(page.fetchLimit()).toList();
        }
        public List<Course> visibleTo(long id) { throw new AssertionError("Unbounded read is forbidden"); }
    }
}
