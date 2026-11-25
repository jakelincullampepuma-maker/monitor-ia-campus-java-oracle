package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.monitorcampus.application.*;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.backend.security.*;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Actual signed JWT boundary in standalone HTTP tests only; production chain remains denyAll. */
class AcademicSignedHttpFlowTest {
    final MutableClock clock = new MutableClock();
    final Rs256AcademicTokens tokens = tokens(clock);
    final Fixture data = new Fixture();
    final SpringSecurityActorProvider identity = new SpringSecurityActorProvider();
    final VerifiedAcademicContextFilter filter = new VerifiedAcademicContextFilter(
        new AuthenticateAcademicToken(tokens, data::state, data, clock), request -> true);
    final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MyCoursesController(
        new MyCoursesService(new MyCourses(identity, data, data))))
        .setControllerAdvice(new AcademicApiExceptionHandler()).addFilters(filter).build();
    final JsonMapper json = new JsonMapper();

    @AfterEach void cleared() { assertNull(SecurityContextHolder.getContext().getAuthentication()); SecurityContextHolder.clearContext(); }

    @Test void realSignedStudentsAndProfessorsHaveSeparateStablePagesAndOnlyFourCourseFields() throws Exception {
        for (long actor : new long[]{71,72,73,74}) {
            var first = response(signed(actor).param("limit","1"),200);
            var item = first.get("items").get(0); assertEquals(4,item.size());
            assertEquals(actor*10,item.get("id").asLong());
            assertTrue(item.has("codigo") && item.has("nombre") && item.has("activo"));
            assertTrue(first.get("hasNext").asBoolean());
            var next = response(signed(actor).param("limit","1").param("afterId",Long.toString(actor*10)),200);
            assertEquals(actor*10+1,next.get("items").get(0).get("id").asLong());
            assertFalse(next.get("hasNext").asBoolean()); assertTrue(next.get("nextAfterId").isNull());
        }
        assertEquals(List.of(71L,71L,72L,72L,73L,73L,74L,74L),data.courseActors);
    }

    @Test void headersParametersBodiesAndPreviousRequestsCannotSupplyOrChangeVerifiedIdentity() throws Exception {
        var own = response(signed(71).header("X-User-Id","72").header("X-Role","profesor"),200);
        assertEquals(710,own.get("items").get(0).get("id").asLong());
        // token_type is "bearer" in the proposed response; only the scheme is case-insensitive.
        response(get("/api/v1/me/cursos").header("Authorization","bearer "+tokens.issue(71,1).value()),200);
        response(signed(71).param("userId","72"),400);
        response(signed(71).contentType("application/json").content("{\"userId\":72,\"role\":\"profesor\"}"),400);
        response(get("/api/v1/me/cursos").header("X-User-Id","71").header("X-Role","estudiante"),401);
        // Unknown query fields are rejected by the existing controller before identity lookup.
        response(get("/api/v1/me/cursos").param("access_token",tokens.issue(71,1).value()),400);
        response(signed(72),200);
        assertEquals(List.of(71L,71L,72L),data.courseActors);
    }

    @Test void malformedDuplicateExpiredRevokedInactiveOrMissingCredentialsNeverReachCourseQueries() throws Exception {
        for (String header : List.of("Basic invalid","Bearer x.y.z","Bearer ","Bearer "+ "x".repeat(8200)))
            response(get("/api/v1/me/cursos").header("Authorization",header),401);
        response(signed(71).header("Authorization","Bearer invalid"),401);
        data.states.put(71L,new CredentialStateQueries.State(71,2,true,null)); response(signed(71),401);
        data.states.remove(71L); response(signed(71),401);
        data.actors.put(72L,new CourseAccess.Actor(72,CampusRole.estudiante,false)); response(signed(72),401);
        String token = tokens.issue(73,1).value(); clock.now = NOW.plusSeconds(300);
        response(get("/api/v1/me/cursos").header("Authorization","Bearer "+token),401);
        assertTrue(data.courseActors.isEmpty());
    }

    @Test void repositoryIdentityAndAuthorizationFailuresMapToSanitized400401403And503() throws Exception {
        response(signed(71).param("limit","101"),400);
        data.identityFailure = true; response(signed(71),503); data.identityFailure = false;
        data.courseFailure = true; response(signed(71),503); data.courseFailure = false;
        // Account changed between token/live account verification and the use-case authorization read.
        data.actorReads = 0; data.denyAfterVerified = true; response(signed(71),403);
        assertEquals(List.of(71L),data.courseActors);
    }

    @Test void signedIdentityFlowsIntoOwnGradesAttendanceAndAssignedProfessorRules() throws Exception {
        var authorization = new AcademicReadAuthorizer(identity,data,(actor,course,student) ->
            Optional.of(new AcademicRecordAccessQueries.Context(actor,course,student,
                course==10 && (student==71 || student==72), actor==73)));
        List<AcademicReadScope> scopes = new ArrayList<>();
        var grades = new ReadGrades(authorization,(scope,page) -> {
            scopes.add(scope); return List.of(new GradeQueries.Grade(1,2,scope.courseId(),scope.studentUserId(),new BigDecimal("15.00")));
        });
        var attendance = new ReadAttendance(authorization,(scope,page) -> {
            scopes.add(scope); return List.of(new AttendanceQueries.Attendance(1,2,scope.courseId(),scope.studentUserId(),AttendanceStatus.PRESENTE));
        });
        var page = new AcademicRecordPageRequest(0,20);
        asSigned(71,() -> { grades.readOwn(10,page); attendance.readOwn(10,page);
            assertThrows(AcademicAccess.Denied.class,() -> grades.readAssignedStudent(10,72,page));
            assertThrows(AcademicAccess.Denied.class,() -> attendance.readAssignedStudent(10,72,page)); });
        asSigned(72,() -> { grades.readOwn(10,page); attendance.readOwn(10,page); });
        asSigned(73,() -> { grades.readAssignedStudent(10,71,page); attendance.readAssignedStudent(10,72,page);
            assertThrows(AcademicAccess.Denied.class,() -> grades.readOwn(10,page));
            assertThrows(AcademicAccess.Denied.class,() -> grades.readAssignedStudent(11,71,page)); });
        asSigned(74,() -> {
            assertThrows(AcademicAccess.Denied.class,() -> grades.readAssignedStudent(10,71,page));
            assertThrows(AcademicAccess.Denied.class,() -> attendance.readAssignedStudent(10,71,page)); });
        assertEquals(List.of(71L,71L,72L,72L,73L,73L),scopes.stream().map(AcademicReadScope::actorUserId).toList());
        assertEquals(List.of(71L,71L,72L,72L,71L,72L),scopes.stream().map(AcademicReadScope::studentUserId).toList());
        data.actors.put(71L,new CourseAccess.Actor(71,CampusRole.estudiante,false));
        var inactive = new MockHttpServletRequest("GET","/offline/record-case");
        inactive.addHeader("Authorization","Bearer "+tokens.issue(71,1).value());
        var rejected = new MockHttpServletResponse();
        filter.doFilter(inactive,rejected,(req,res) -> fail("Inactive identity must not reach either record service"));
        assertEquals(401,rejected.getStatus());
        assertEquals(6,scopes.size());
    }

    private void asSigned(long id, Runnable operation) throws Exception {
        var request = new MockHttpServletRequest("GET","/offline/record-case");
        request.addHeader("Authorization","Bearer "+tokens.issue(id,1).value());
        request.addHeader("X-User-Id","999"); request.addHeader("X-Role","admin");
        boolean[] executed = {false};
        filter.doFilter(request,new MockHttpServletResponse(),(req,res) -> { executed[0] = true; operation.run(); });
        assertTrue(executed[0],"A valid signed request must reach the actual use case");
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
    private MockHttpServletRequestBuilder signed(long id) {
        return get("/api/v1/me/cursos").header("Authorization","Bearer "+tokens.issue(id,1).value());
    }
    private JsonNode response(MockHttpServletRequestBuilder request, int expected) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse(); assertEquals(expected,response.getStatus());
        var body = json.readTree(response.getContentAsString());
        if (expected != 200) {
            assertEquals(1,body.size()); assertTrue(body.has("detail"));
            for (String internal : List.of("PRIVATE_SENTINEL","Exception","SELECT","password","access_token","eyJ"))
                assertFalse(body.toString().contains(internal));
        }
        return body;
    }
    static final class Fixture implements AcademicActorQueries, PagedCourseQueries {
        final Map<Long,CourseAccess.Actor> actors = new HashMap<>();
        final Map<Long,CredentialStateQueries.State> states = new HashMap<>();
        final List<Long> courseActors = new ArrayList<>();
        boolean identityFailure, courseFailure, denyAfterVerified;
        int actorReads;
        Fixture() {
            for (long id : new long[]{71,72,73,74}) {
                actors.put(id,new CourseAccess.Actor(id,id<73 ? CampusRole.estudiante : CampusRole.profesor,true));
                states.put(id,new CredentialStateQueries.State(id,1,true,null));
            }
        }
        Optional<CredentialStateQueries.State> state(long id) {
            if (identityFailure) throw new IllegalStateException("PRIVATE_SENTINEL identity unavailable");
            return Optional.ofNullable(states.get(id));
        }
        @Override public Optional<CourseAccess.Actor> findByUserId(long id) {
            actorReads++;
            if (denyAfterVerified && actorReads % 2 == 0) return Optional.of(new CourseAccess.Actor(id,CampusRole.estudiante,false));
            return Optional.ofNullable(actors.get(id));
        }
        @Override public List<Course> visibleTo(long id, CoursePageRequest page) {
            courseActors.add(id);
            if (courseFailure) throw new QueryTimeoutException("PRIVATE_SENTINEL SELECT");
            return List.of(new Course(id*10,"OFFLINE","Offline",true),new Course(id*10+1,"OFFLINE","Offline",true))
                .stream().filter(course -> course.id()>page.afterId())
                .filter(course -> page.activo()==null || course.activo()==page.activo())
                .sorted(Comparator.comparingLong(Course::id)).limit(page.fetchLimit()).toList();
        }
        @Override public List<Course> visibleTo(long id) { throw new AssertionError("Unbounded read"); }
    }
}
