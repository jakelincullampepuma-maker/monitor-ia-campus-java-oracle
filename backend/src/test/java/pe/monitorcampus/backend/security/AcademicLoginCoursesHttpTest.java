package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.monitorcampus.application.*;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.backend.*;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Two-request HTTP flow with real BCrypt/signatures and memory-only infrastructure in tests. */
class AcademicLoginCoursesHttpTest {
    static final char[] PASSWORD = password();
    static final String HASH = hash(PASSWORD);
    final MutableClock clock = new MutableClock();
    final JsonMapper json = new JsonMapper();
    final Fixture fixture = new Fixture();
    final AcademicAuthenticationPreparation.Components auth = AcademicAuthenticationPreparation.prepare(
        new JwtSigningConfiguration(POLICY, "offline-ephemeral",
            Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().resolve("not-created-jwt.json")),
        ExternalJwtConfigurationTest.ephemeralSource(), fixture::credentials, fixture::state, fixture,
        fixture::reserve, SharedLoginAttemptStoreTest.ephemeralKey(), "offline",
        new WindowedLoginAttemptGate.Limits(100, 100, 2, Duration.ofSeconds(60)), HASH, clock);
    final MockMvc http = MockMvcBuilders.standaloneSetup(new OfflineLoginEndpoint(auth.loginHttp()),
        new MyCoursesController(new MyCoursesService(new MyCourses(new SpringSecurityActorProvider(), fixture, fixture))))
        .setControllerAdvice(new AcademicApiExceptionHandler())
        .addFilters(new VerifiedAcademicContextFilter(auth.authentication(), request -> true)).build();

    @AfterAll static void erase() { Arrays.fill(PASSWORD, '\0'); }
    @AfterEach void contextIsNotRetained() { assertNull(SecurityContextHolder.getContext().getAuthentication()); }

    @Test void httpLoginTokenFeedsCourseAuthorizationPaginationAndIsolationForBothRoles() throws Exception {
        for (long id : new long[]{71, 72, 81, 82}) {
            String token = login(id);
            var result = http.perform(get("/api/v1/me/cursos").secure(true)
                .header("Authorization", "bearer " + token).header("X-User-Id", "999").header("X-Role", "admin")
                .param("limit", "1")).andReturn().getResponse();
            assertEquals(200, result.getStatus());
            var page = json.readTree(result.getContentAsString());
            assertEquals(Set.of("items", "limit", "hasNext", "nextAfterId"), page.propertyNames());
            assertEquals(1, page.get("limit").asInt());
            if (id == 82) { // Active professor without assignments gets no other professor's courses.
                assertEquals(0, page.get("items").size()); assertFalse(page.get("hasNext").asBoolean());
                assertTrue(page.get("nextAfterId").isNull()); continue;
            }
            var item = page.get("items").get(0);
            assertEquals(Set.of("id", "codigo", "nombre", "activo"), item.propertyNames());
            assertEquals(id * 10, item.get("id").asLong()); assertTrue(page.get("hasNext").asBoolean());
            var next = http.perform(get("/api/v1/me/cursos").secure(true)
                .header("Authorization", "Bearer " + token).param("limit", "1")
                .param("afterId", Long.toString(page.get("nextAfterId").asLong()))).andReturn().getResponse();
            assertEquals(200, next.getStatus());
            var last = json.readTree(next.getContentAsString());
            assertEquals(id * 10 + 1, last.get("items").get(0).get("id").asLong());
            assertFalse(last.get("hasNext").asBoolean()); assertTrue(last.get("nextAfterId").isNull());
        }
        assertEquals(List.of(71L,71L,72L,72L,81L,81L,82L), fixture.courseActors);
        // Login never supplies a session/cookie identity for subsequent requests.
        assertError(http.perform(get("/api/v1/me/cursos")).andReturn().getResponse(), 401);
    }

    @Test void accountChangesBetweenHttpLoginAndCoursesDenyOrFailClosedBeforeReadingCourses() throws Exception {
        String token = login(71);
        fixture.currentVersion = 2;
        assertCoursesError(token, 401);
        fixture.currentVersion = 1; fixture.inactive = true;
        assertCoursesError(token, 401);
        fixture.inactive = false; fixture.unavailable = true;
        assertCoursesError(token, 503);
        fixture.unavailable = false; clock.now = NOW.plusSeconds(300);
        assertCoursesError(token, 401);
        assertTrue(fixture.courseActors.isEmpty());
    }

    @Test void invalidHttpDoesNotSpendBudgetsAndSharedBudgetDenialDoesNotReachCredentials() throws Exception {
        byte[] body = loginBody(71);
        try {
            assertError(http.perform(post("/api/v1/auth/login").secure(true).contentType("application/json")
                .content(body).queryParam("userId", "72")).andReturn().getResponse(), 400);
            assertEquals(0, fixture.credentialReads);
            assertTrue(fixture.budgets.isEmpty());
            login(71); login(71);
            var limited = http.perform(post("/api/v1/auth/login").secure(true).contentType("application/json")
                .header("X-Forwarded-For", "untrusted-source").content(body)).andReturn().getResponse();
            assertError(limited, 429);
            assertEquals("60", limited.getHeader("Retry-After"));
            assertEquals(2, fixture.credentialReads);
            assertTrue(fixture.courseActors.isEmpty());
        } finally { Arrays.fill(body, (byte)0); }
    }

    String login(long id) throws Exception {
        byte[] body = loginBody(id);
        try {
            var response = http.perform(post("/api/v1/auth/login").secure(true).contentType("application/json")
                .content(body)).andReturn().getResponse();
            assertEquals(200, response.getStatus());
            assertEquals("no-store", response.getHeader("Cache-Control"));
            assertEquals("no-cache", response.getHeader("Pragma"));
            var result = json.readTree(response.getContentAsString());
            assertEquals(Set.of("access_token", "token_type", "expires_in", "rol"), result.propertyNames());
            assertEquals("bearer", result.get("token_type").asString());
            assertEquals(300, result.get("expires_in").asInt());
            assertEquals(id < 80 ? "estudiante" : "profesor", result.get("rol").asString());
            return result.get("access_token").asString();
        } finally { Arrays.fill(body, (byte)0); }
    }
    byte[] loginBody(long id) {
        return json.writeValueAsBytes(Map.of("identificador", "synthetic-" + id, "password", new String(PASSWORD)));
    }
    void assertCoursesError(String token, int status) throws Exception {
        assertError(http.perform(get("/api/v1/me/cursos").header("Authorization", "Bearer " + token))
            .andReturn().getResponse(), status);
    }
    void assertError(org.springframework.mock.web.MockHttpServletResponse response, int status) throws Exception {
        assertEquals(status, response.getStatus());
        JsonNode body = json.readTree(response.getContentAsString());
        assertEquals(Set.of("detail"), body.propertyNames());
        assertFalse(body.toString().contains("PRIVATE_SENTINEL"));
        assertFalse(body.toString().contains("access_token"));
    }

    // Never eligible for normal component scanning. Standalone MockMvc registers it explicitly.
    @RestController
    @Profile("offline-login-contract-harness")
    static class OfflineLoginEndpoint {
        private final AcademicLoginHttpHandler handler;
        OfflineLoginEndpoint(AcademicLoginHttpHandler handler) { this.handler = handler; }
        @PostMapping("/api/v1/auth/login")
        ResponseEntity<?> login(HttpServletRequest request) {
            return handler.handle(request, "offline-server-derived-source");
        }
    }

    final class Fixture implements AcademicActorQueries, PagedCourseQueries {
        final List<Long> courseActors = new ArrayList<>();
        final Map<String,Integer> budgets = new HashMap<>();
        int credentialReads; long currentVersion = 1; boolean inactive, unavailable;
        Optional<AcademicCredentials.Credential> credentials(String identifier) {
            credentialReads++;
            return List.of(71L,72L,81L,82L).stream().filter(id -> identifier.equals("synthetic-" + id)).findFirst()
                .map(id -> new AcademicCredentials.Credential(state(id).orElseThrow(), HASH));
        }
        Optional<CredentialStateQueries.State> state(long id) {
            if (unavailable) throw new IllegalStateException("PRIVATE_SENTINEL");
            return Optional.of(new CredentialStateQueries.State(id,currentVersion,true,null));
        }
        @Override public Optional<CourseAccess.Actor> findByUserId(long id) {
            return Optional.of(new CourseAccess.Actor(id,id < 80 ? CampusRole.estudiante : CampusRole.profesor,!inactive));
        }
        @Override public List<Course> visibleTo(long id) { throw new AssertionError("Bounded query required"); }
        @Override public List<Course> visibleTo(long id, CoursePageRequest page) {
            courseActors.add(id);
            if (id == 82) return List.of();
            return List.of(new Course(id*10,"SYNTH-1","Curso sintético",true),
                new Course(id*10+1,"SYNTH-2","Curso sintético siguiente",true)).stream()
                .filter(course -> course.id() > page.afterId()).limit(page.fetchLimit()).toList();
        }
        synchronized SharedLoginBudgetBackend.Reservation reserve(List<SharedLoginBudgetBackend.Counter> counters, java.time.Instant expiry) {
            boolean allowed = counters.stream().allMatch(counter -> budgets.getOrDefault(counter.key(),0) < counter.maximum());
            if (allowed) counters.forEach(counter -> budgets.merge(counter.key(),1,Integer::sum));
            return new SharedLoginBudgetBackend.Reservation(allowed,expiry);
        }
    }
}
