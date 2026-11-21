package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.monitorcampus.application.*;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;

/** Standalone controller unit tests with test-only identity fixtures, not production authentication. */
class MyCoursesControllerTest {
    @Test void serializesOnlyRestrictedCourseFieldsAndSeparatePaginationMetadata() throws Exception {
        var fixture = new Fixture();
        fixture.rows = List.of(new CourseQueries.Course(10, "OFFLINE", "Offline", true));
        var response = fixture.mvc().perform(get("/api/v1/me/cursos")).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        String body = response.getContentAsString();
        for (String field : List.of("\"id\":10", "\"codigo\":\"OFFLINE\"", "\"nombre\":\"Offline\"", "\"activo\":true", "\"hasNext\":false"))
            assertTrue(body.contains(field), field);
        for (String forbidden : List.of("descripcion", "periodo", "usuarioId", "password", "total")) assertFalse(body.contains(forbidden));
    }

    @Test void acceptsOnlyTypedPaginationAndActiveFilter() throws Exception {
        var fixture = new Fixture();
        assertEquals(200, fixture.mvc().perform(get("/api/v1/me/cursos").param("afterId", "10").param("limit", "1")
            .param("activo", "false")).andReturn().getResponse().getStatus());
        assertEquals(new CoursePageRequest(10, 1, false), fixture.page);
    }

    @Test void rejectsClientActorIdsRolesUnknownFiltersDuplicateValuesAndSqlFragments() throws Exception {
        var fixture = new Fixture(); var mvc = fixture.mvc();
        for (String field : List.of("userId", "authenticatedUserId", "estudianteId", "profesorId", "role", "sort", "search"))
            assertEquals(400, mvc.perform(get("/api/v1/me/cursos").param(field, "999")).andReturn().getResponse().getStatus());
        assertEquals(400, mvc.perform(get("/api/v1/me/cursos").param("limit", "1", "100")).andReturn().getResponse().getStatus());
        assertEquals(400, mvc.perform(get("/api/v1/me/cursos").param("afterId", "0 OR 1=1")).andReturn().getResponse().getStatus());
        assertEquals(0, fixture.actorCalls);
    }

    @Test void invalidLimitsCursorAndBooleanDoNotReachRepositories() throws Exception {
        var fixture = new Fixture(); var mvc = fixture.mvc();
        for (String limit : List.of("0", "-1", "101", "2147483648"))
            assertEquals(400, mvc.perform(get("/api/v1/me/cursos").param("limit", limit)).andReturn().getResponse().getStatus());
        assertEquals(400, mvc.perform(get("/api/v1/me/cursos").param("afterId", "-1")).andReturn().getResponse().getStatus());
        assertEquals(400, mvc.perform(get("/api/v1/me/cursos").param("activo", "untrusted")).andReturn().getResponse().getStatus());
        assertEquals(0, fixture.actorCalls);
    }

    @Test void missingIdentityAndInactiveActorAreDistinctFromEmptyCourses() throws Exception {
        var fixture = new Fixture(); fixture.identity = OptionalLong.empty();
        assertEquals(401, fixture.mvc().perform(get("/api/v1/me/cursos")).andReturn().getResponse().getStatus());
        assertEquals(0, fixture.actorCalls);
        fixture.identity = OptionalLong.of(71); fixture.active = false;
        assertEquals(403, fixture.mvc().perform(get("/api/v1/me/cursos")).andReturn().getResponse().getStatus());
        fixture.active = true;
        assertEquals(200, fixture.mvc().perform(get("/api/v1/me/cursos")).andReturn().getResponse().getStatus());
    }

    @Test void databaseErrorsAreSanitizedAndNeverConvertedIntoAnEmptySuccess() throws Exception {
        var fixture = new Fixture(); fixture.failure = true;
        var response = fixture.mvc().perform(get("/api/v1/me/cursos")).andReturn().getResponse();
        assertEquals(503, response.getStatus());
        assertFalse(response.getContentAsString().contains("PRIVATE_SENTINEL"));
        assertFalse(response.getContentAsString().contains("SELECT"));
    }

    @Test void unexpectedFailuresAreSanitizedAndDoNotBecomeEmptySuccess() throws Exception {
        var fixture = new Fixture(); fixture.unexpected = new RuntimeException("PRIVATE_SENTINEL internal cause");
        var response = fixture.mvc().perform(get("/api/v1/me/cursos")).andReturn().getResponse();
        assertEquals(500, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"detail\":"));
        assertFalse(response.getContentAsString().contains("PRIVATE_SENTINEL"));
        assertFalse(response.getContentAsString().contains("RuntimeException"));
    }

    @Test void identityDependencyFailureIsSanitizedAndStopsBeforeAcademicQueries() throws Exception {
        var fixture = new Fixture();
        var useCase = new MyCourses(() -> { throw new pe.monitorcampus.application.identity.AcademicIdentityUnavailable(); }, fixture, fixture);
        var mvc = MockMvcBuilders.standaloneSetup(new MyCoursesController(new MyCoursesService(useCase)))
            .setControllerAdvice(new AcademicApiExceptionHandler()).build();
        var response = mvc.perform(get("/api/v1/me/cursos")).andReturn().getResponse();
        assertEquals(503, response.getStatus());
        assertEquals("{\"detail\":\"Servicio de identidad temporalmente no disponible.\"}", response.getContentAsString());
        assertEquals(0, fixture.actorCalls);
    }

    private static final class Fixture implements PagedCourseQueries, AcademicActorQueries {
        OptionalLong identity = OptionalLong.of(71);
        boolean active = true, failure;
        RuntimeException unexpected;
        int actorCalls;
        List<Course> rows = List.of();
        CoursePageRequest page;
        MockMvc mvc() { return MockMvcBuilders.standaloneSetup(
            new MyCoursesController(new MyCoursesService(new MyCourses(() -> identity, this, this))))
            .setControllerAdvice(new AcademicApiExceptionHandler()).build(); }
        public Optional<CourseAccess.Actor> findByUserId(long id) { actorCalls++; return Optional.of(new CourseAccess.Actor(id, CampusRole.estudiante, active)); }
        public List<Course> visibleTo(long id, CoursePageRequest request) {
            page = request;
            if (failure) throw new DataAccessResourceFailureException("PRIVATE_SENTINEL SELECT internal data");
            if (unexpected != null) throw unexpected;
            return rows;
        }
        public List<Course> visibleTo(long id) { throw new AssertionError("Unbounded query is not used by this endpoint"); }
    }
}
