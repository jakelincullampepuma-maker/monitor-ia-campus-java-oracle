package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import pe.monitorcampus.application.*;
import pe.monitorcampus.backend.security.AcademicPrincipal;
import pe.monitorcampus.domain.CourseAccess;

/** A registered controller must still be denied by the actual security chain. No Oracle. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"preparation", "academic-courses", "academic-records-preparation"})
@Import(MyCoursesSecurityTest.UnreachablePorts.class)
class MyCoursesSecurityTest {
    @LocalServerPort int port;
    @Autowired WebApplicationContext context;
    @Autowired List<SecurityFilterChain> securityChains;

    @Test void proposedLoginRemainsClosedAndCannotIssueCredentials() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context)
            .addFilters(new FilterChainProxy(securityChains)).build();
        var response = mvc.perform(post("/api/v1/auth/login")
            .contentType("application/json").content("{}")).andReturn().getResponse();
        assertEquals(403, response.getStatus(), "Production CSRF/security must reject this POST");
        assertFalse(response.getContentAsString().contains("access_token"));
    }

    @Test void evenMappedAuthenticatedIdentityCannotOpenProductionAcademicRoutes() throws Exception {
        // Retain every production filter, including its denyAll authorization and error handlers.
        // Insert only a test identity after context loading; do not replace the authorization policy.
        var testChains = new ArrayList<SecurityFilterChain>();
        for (var chain : securityChains) {
            var actual = assertInstanceOf(DefaultSecurityFilterChain.class, chain);
            var filters = new ArrayList<Filter>();
            boolean inserted = false;
            for (Filter filter : actual.getFilters()) {
                filters.add(filter);
                if (filter instanceof SecurityContextHolderFilter) {
                    filters.add((request, response, next) -> {
                        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                            new AcademicPrincipal(71), null, List.of()));
                        try { next.doFilter(request, response); }
                        finally { SecurityContextHolder.clearContext(); }
                    });
                    inserted = true;
                }
            }
            assertTrue(inserted, "The fixture must follow the actual context-loading filter");
            testChains.add(new DefaultSecurityFilterChain(actual.getRequestMatcher(), filters));
        }
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new FilterChainProxy(testChains)).build();
        for (String path : List.of("/api/v1/me/cursos", "/api/v1/me/notas", "/api/v1/me/asistencias",
            "/api/v1/me/cursos/10/notas","/api/v1/me/cursos/10/asistencias",
            "/api/v1/cursos/10/estudiantes/71/notas","/api/v1/cursos/10/estudiantes/71/asistencias")) {
            var response = mvc.perform(get(path)).andReturn().getResponse();
            assertEquals(403, response.getStatus());
            assertEquals("{\"detail\":\"Acceso académico no autorizado.\"}", response.getContentAsString());
            assertTrue(response.getContentType().startsWith("application/json"));
        }
    }

    @Test void evenAnEnabledControllerCannotUseClientIdentityOrBypassClosedSecurity() throws Exception {
        for (String path : List.of("/api/v1/me/cursos", "/api/v1/me/cursos?userId=999", "/api/v1/me/cursos?limit=1&afterId=10")) {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("X-User-Id", "999").header("X-Role", "admin")
                .header("Authorization", "Bearer offline-untrusted-test-value")
                .header("Content-Type", "application/json")
                .method("GET", HttpRequest.BodyPublishers.ofString("{\"userId\":999,\"role\":\"admin\"}")).build();
            var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(401, response.statusCode());
            assertFalse(response.body().contains("items"));
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class UnreachablePorts {
        @Bean AuthenticatedActorProvider identities() {
            return () -> { throw new AssertionError("Security must stop the request before identity resolution"); };
        }
        @Bean CourseQueries queries() { return new UnreachableQueries(); }
        @Bean AcademicRecordAccessQueries links() {
            return (actor,course,student) -> { throw new AssertionError("Closed routes cannot read scope"); };
        }
        @Bean PublishedGradeQueries publishedGrades() {
            return (scope,page) -> { throw new AssertionError("Closed routes cannot read grades"); };
        }
        @Bean AttendanceQueries attendance() {
            return (scope,page) -> { throw new AssertionError("Closed routes cannot read attendance"); };
        }
    }

    @Test void courseProfileCannotCreateTheUseCaseWithoutARealIdentitySource() {
        new ApplicationContextRunner()
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("academic-courses"))
            .withUserConfiguration(CoursesPreparationConfiguration.class)
            .withBean(CourseQueries.class, UnreachableQueries::new)
            .run(context -> {
                Throwable failure = context.getStartupFailure();
                assertNotNull(failure);
                while (failure.getCause() != null) failure = failure.getCause();
                assertInstanceOf(org.springframework.beans.factory.NoSuchBeanDefinitionException.class, failure);
                assertTrue(failure.getMessage().contains("AuthenticatedActorProvider"));
            });
    }

    @Test void recordProfileCannotSubstituteRawGradesForAnApprovedPublicationAdapter() {
        new ApplicationContextRunner()
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("academic-records-preparation"))
            .withUserConfiguration(AcademicRecordsPreparationConfiguration.class)
            .withBean(AuthenticatedActorProvider.class,() -> () -> java.util.OptionalLong.empty())
            .withBean(CourseQueries.class,UnreachableQueries::new)
            .withBean(AcademicRecordAccessQueries.class,() -> (actor,course,student) -> java.util.Optional.empty())
            .withBean(GradeQueries.class,() -> (scope,page) -> List.of())
            .withBean(AttendanceQueries.class,() -> (scope,page) -> List.of())
            .run(context -> {
                assertNotNull(context.getStartupFailure());
                assertTrue(context.getStartupFailure().getMessage().contains("PublishedGradeQueries"));
            });
    }

    /* Test fixtures are never packaged into the application. */

    static class UnreachableQueries implements PagedCourseQueries, AcademicActorQueries {
        public List<Course> visibleTo(long id) { throw new AssertionError("No unbounded query is permitted"); }
        public List<Course> visibleTo(long id, CoursePageRequest request) { throw new AssertionError("No repository invocation is permitted"); }
        public Optional<CourseAccess.Actor> findByUserId(long id) { throw new AssertionError("No identity lookup is permitted"); }
    }
}
