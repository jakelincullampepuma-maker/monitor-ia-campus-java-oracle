package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.monitorcampus.application.*;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.backend.*;
import pe.monitorcampus.oracleadapter.JdbcAcademicAuthQueries;
import tools.jackson.databind.json.JsonMapper;

/** Real auth JDBC adapter + BCrypt + external-key loader + shared-store port + signed HTTP, all offline. */
class JdbcAuthenticationFlowTest {
    static final char[] PASSWORD=password();
    static final String HASH=hash(PASSWORD);
    final MutableClock clock=new MutableClock();
    final JsonMapper json=new JsonMapper();
    final AtomicInteger databaseReads=new AtomicInteger();
    long version=1;
    boolean active=true,databaseFailure,limiterFailure;
    int courseReads;
    final AcademicAuthenticationPreparation.Components components;
    final MockMvc courses;
    JdbcAuthenticationFlowTest() throws Exception {
        var source=mock(DataSource.class);
        when(source.getConnection()).thenAnswer(invocation -> {
            databaseReads.incrementAndGet();
            if (databaseFailure) throw new SQLException("PRIVATE_SENTINEL","08006");
            var connection=mock(Connection.class);
            when(connection.prepareStatement(anyString())).thenAnswer(prepare -> statement(prepare.getArgument(0)));
            return connection;
        });
        var queries=new JdbcAcademicAuthQueries(source);
        var configuration=new JwtSigningConfiguration(POLICY,"offline-ephemeral",
            Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().resolve("not-created-jwt.json"));
        components=AcademicAuthenticationPreparation.prepare(configuration,ExternalJwtConfigurationTest.ephemeralSource(),
            queries.credentials(),queries.states(),queries.actors(),(counters,end) -> {
                if (limiterFailure) throw new IllegalStateException("PRIVATE_SENTINEL");
                return new SharedLoginBudgetBackend.Reservation(true,end);
            },SharedLoginAttemptStoreTest.ephemeralKey(),"offline",new WindowedLoginAttemptGate.Limits(100,50,30,Duration.ofSeconds(60)),HASH,clock);
        var identity=new SpringSecurityActorProvider();
        var service=new MyCoursesService(new MyCourses(identity,queries.actors(),new PagedCourseQueries() {
            @Override public List<Course> visibleTo(long actor,CoursePageRequest page) {
                courseReads++; return List.of(new Course(1,"SYNTHETIC","Offline course",true));
            }
            @Override public List<Course> visibleTo(long actor) { throw new AssertionError("Use the bounded port"); }
        }));
        courses=MockMvcBuilders.standaloneSetup(new MyCoursesController(service))
            .setControllerAdvice(new AcademicApiExceptionHandler())
            .addFilters(new VerifiedAcademicContextFilter(components.authentication(),request -> true)).build();
        assertEquals(0,databaseReads.get(),"Preparation must not acquire a connection");
    }
    @AfterAll static void erase() { Arrays.fill(PASSWORD,'\0'); }
    @AfterEach void clear() { assertNull(SecurityContextHolder.getContext().getAuthentication()); SecurityContextHolder.clearContext(); }

    @Test void actualPreparedLoginThroughJdbcPortsProducesASignedIdentityAcceptedByTheCoursesUseCase() throws Exception {
        String token=loginToken();
        assertEquals(71,components.authentication().authenticate(token));
        var response=courses.perform(get("/api/v1/me/cursos").header("Authorization","Bearer "+token)
            .header("X-User-Id","999").header("X-Role","admin")).andReturn().getResponse();
        assertEquals(200,response.getStatus()); assertEquals(4,json.readTree(response.getContentAsString()).get("items").get(0).size());
        assertEquals(1,courseReads);
    }

    @Test void wrongPasswordUnknownUserAndInactiveAcademicAccountReturnTheSameUnauthorizedResponse() {
        var wrong=login("offline-academic","deliberately-incorrect");
        var unknown=login("unknown-offline",new String(PASSWORD));
        active=false; var inactive=login("offline-academic",new String(PASSWORD));
        for (var response:List.of(wrong,unknown,inactive)) {
            assertEquals(401,response.getStatusCode().value()); assertEquals(wrong.getBody(),response.getBody());
        }
        assertEquals(0,courseReads);
    }

    @Test void changedCredentialVersionInactiveStateAndExpiredTokenCannotReachCourseData() throws Exception {
        String token=loginToken();
        version=2; assertEquals(401,courseStatus(token));
        version=1; active=false; assertEquals(401,courseStatus(token));
        active=true; clock.now=NOW.plusSeconds(300); int reads=databaseReads.get();
        assertEquals(401,courseStatus(token)); assertEquals(reads,databaseReads.get());
        assertEquals(0,courseReads);
    }

    @Test void connectionFailureAndAtomicLimiterFailureAreSanitizedAndNeverFallBackToAllow() {
        databaseFailure=true; var unavailable=login("offline-academic",new String(PASSWORD));
        assertEquals(503,unavailable.getStatusCode().value());
        databaseFailure=false; limiterFailure=true; int reads=databaseReads.get();
        var limited=login("offline-academic",new String(PASSWORD)); assertEquals(503,limited.getStatusCode().value());
        assertEquals(reads,databaseReads.get(),"Limiter failure stops before credential reads");
        for (var response:List.of(unavailable,limited)) {
            String body=json.writeValueAsString(response.getBody());
            assertFalse(body.contains("PRIVATE_SENTINEL")); assertFalse(body.contains("Exception"));
            assertFalse(body.contains("PASSWORD_BCRYPT"));
        }
    }

    org.springframework.http.ResponseEntity<?> login(String identifier,String password) {
        var request=new MockHttpServletRequest("POST","/api/v1/auth/login");
        request.setSecure(true); request.setContentType("application/json");
        byte[] body=json.writeValueAsBytes(Map.of("identificador",identifier,"password",password));
        try { request.setContent(body); return components.loginHttp().handle(request,"offline-source-opaque"); }
        finally { Arrays.fill(body,(byte)0); }
    }
    String loginToken() {
        var response=login("offline-academic",new String(PASSWORD)); assertEquals(200,response.getStatusCode().value());
        return (String)((Map<?,?>)response.getBody()).get("access_token");
    }
    int courseStatus(String token) throws Exception {
        return courses.perform(get("/api/v1/me/cursos").header("Authorization","Bearer "+token)).andReturn().getResponse().getStatus();
    }
    PreparedStatement statement(String sql) throws Exception {
        var statement=mock(PreparedStatement.class); var values=new HashMap<Integer,Object>();
        doAnswer(invocation -> { values.put(invocation.getArgument(0),invocation.getArgument(1)); return null; })
            .when(statement).setString(anyInt(),anyString());
        doAnswer(invocation -> { values.put(invocation.getArgument(0),invocation.getArgument(1)); return null; })
            .when(statement).setObject(anyInt(),any());
        when(statement.executeQuery()).thenAnswer(invocation -> {
            var rows=mock(ResultSet.class); var cursor=new AtomicInteger();
            boolean exists=!sql.contains("PASSWORD_BCRYPT") || "offline-academic".equals(values.get(1));
            when(rows.next()).thenAnswer(next -> exists && cursor.getAndIncrement()==0);
            when(rows.getBigDecimal(anyString())).thenAnswer(read -> switch ((String)read.getArgument(0)) {
                case "USUARIO_ID","ID" -> BigDecimal.valueOf(71);
                case "VERSION_CREDENCIAL" -> BigDecimal.valueOf(version);
                default -> BigDecimal.ONE;
            });
            when(rows.getString(anyString())).thenAnswer(read -> switch ((String)read.getArgument(0)) {
                case "PASSWORD_BCRYPT" -> HASH;
                case "ROL" -> "estudiante";
                default -> active?"activo":"inactivo";
            });
            return rows;
        });
        return statement;
    }
}
