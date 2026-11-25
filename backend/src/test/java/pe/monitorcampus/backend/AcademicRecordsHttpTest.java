package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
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

/** Real signed JWT/HTTP boundary; only the fixture's publication predicate is synthetic. No Oracle. */
class AcademicRecordsHttpTest {
    final MutableClock clock=new MutableClock();
    final Rs256AcademicTokens tokens=tokens(clock);
    final Map<Long,CourseAccess.Actor> actors=new HashMap<>();
    boolean failure,crossed,wrongOrder;
    int reads;
    final AcademicReadAuthorizer authorizer;
    final MockMvc mvc;
    final JsonMapper json=new JsonMapper();
    AcademicRecordsHttpTest() {
        for (long id:new long[]{71,72,73,74}) actors.put(id,new CourseAccess.Actor(id,id<73?CampusRole.estudiante:CampusRole.profesor,true));
        authorizer=new AcademicReadAuthorizer(new SpringSecurityActorProvider(),id -> Optional.ofNullable(actors.get(id)),
            (actor,course,student) -> Optional.of(new AcademicRecordAccessQueries.Context(actor,course,student,
                course==10 && (student==71 || student==72),actor==73 && course==10)));
        PublishedGradeQueries published=(scope,page) -> {
            reads++; if (failure) throw new QueryTimeoutException("PRIVATE_SENTINEL SELECT credentials");
            // Fixture-only publication data: ID 2 is unpublished, and is excluded BEFORE pagination/lookahead.
            var visible=List.of(1L,3L,4L).stream().filter(id -> id>page.afterId()).limit(page.fetchLimit())
                .map(id -> new GradeQueries.Grade(id,20+id,crossed?11:scope.courseId(),scope.studentUserId(),
                    id==1?null:new BigDecimal("15.50"))).toList();
            return wrongOrder?visible.reversed():visible;
        };
        AttendanceQueries attendance=(scope,page) -> {
            reads++; if (failure) throw new QueryTimeoutException("PRIVATE_SENTINEL SELECT credentials");
            return List.of(1L,2L).stream().filter(id -> id>page.afterId()).limit(page.fetchLimit())
                .map(id -> new AttendanceQueries.Attendance(id,30+id,scope.courseId(),crossed?72:scope.studentUserId(),
                    id==1?AttendanceStatus.TARDE:AttendanceStatus.TARDANZA)).toList();
        };
        var filter=new VerifiedAcademicContextFilter(new AuthenticateAcademicToken(tokens,
            id -> Optional.of(new CredentialStateQueries.State(id,1,true,null)),id -> Optional.ofNullable(actors.get(id)),clock),request -> true);
        mvc=MockMvcBuilders.standaloneSetup(new AcademicRecordsController(new AcademicRecordsService(authorizer,published,attendance)))
            .setControllerAdvice(new AcademicApiExceptionHandler()).addFilters(filter).build();
    }
    @AfterEach void clear() { assertNull(SecurityContextHolder.getContext().getAuthentication()); SecurityContextHolder.clearContext(); }

    @Test void ownGradePagesExposeOnlyApprovedShapePreserveNullAndFilterBeforePagination() throws Exception {
        var first=body(signed(71,"/api/v1/me/cursos/10/notas").param("limit","1"),200);
        assertEquals(4,first.size()); assertEquals(3,first.get("items").get(0).size());
        assertTrue(first.get("items").get(0).get("nota").isNull());
        assertEquals(1,first.get("nextAfterId").asLong());
        var next=body(signed(71,"/api/v1/me/cursos/10/notas").param("limit","1").param("afterId","1"),200);
        assertEquals(3,next.get("items").get(0).get("id").asLong());
        var empty=body(signed(71,"/api/v1/me/cursos/10/notas").param("afterId","4"),200);
        assertEquals(0,empty.get("items").size()); assertFalse(empty.get("hasNext").asBoolean()); assertTrue(empty.get("nextAfterId").isNull());
    }

    @Test void ownAttendancePreservesBothLateStatesWithoutInternalOrBiometricFields() throws Exception {
        var result=body(signed(71,"/api/v1/me/cursos/10/asistencias"),200);
        assertEquals(3,result.get("items").get(0).size());
        assertEquals("TARDE",result.get("items").get(0).get("estado").asString());
        assertEquals("TARDANZA",result.get("items").get(1).get("estado").asString());
    }

    @Test void teacherRequiresBothAssignmentAndStudentEnrollmentAndCannotUseOwnStudentRoutes() throws Exception {
        body(signed(73,"/api/v1/cursos/10/estudiantes/71/notas"),200);
        body(signed(73,"/api/v1/cursos/10/estudiantes/72/asistencias"),200);
        int before=reads;
        for (String suffix:List.of("notas","asistencias")) {
            body(signed(74,"/api/v1/cursos/10/estudiantes/71/"+suffix),403);
            body(signed(73,"/api/v1/cursos/10/estudiantes/999/"+suffix),403);
            body(signed(73,"/api/v1/cursos/11/estudiantes/71/"+suffix),403);
            body(signed(73,"/api/v1/me/cursos/10/"+suffix),403);
            body(signed(71,"/api/v1/cursos/10/estudiantes/72/"+suffix),403);
        }
        assertEquals(before,reads);
    }

    @Test void forgedIdentityParametersBodiesInvalidPagesAndDuplicateFiltersAreRejected() throws Exception {
        String path="/api/v1/me/cursos/10/notas";
        for (String key:List.of("userId","studentUserId","role","activo","access_token"))
            body(signed(71,path).param(key,"72"),400);
        body(signed(71,path).param("limit","1","2"),400);
        for (String value:List.of("","0","101","-1","+1"," 1","1.5","9999999999999999999"))
            body(signed(71,path).param("limit",value),400);
        body(signed(71,path).param("afterId","-1"),400);
        body(signed(71,path).contentType("application/json").content("{\"userId\":72}"),400);
        body(signed(71,"/api/v1/me/cursos/0/notas"),400);
        assertEquals(0,reads);
        var result=body(signed(71,path).header("X-User-Id","72").header("X-Role","admin"),200);
        assertEquals(3,result.get("items").size());
    }

    @Test void absentExpiredOrInactiveIdentityStopsAllRecordReads() throws Exception {
        body(get("/api/v1/me/cursos/10/notas").header("X-User-Id","71"),401);
        actors.put(71L,new CourseAccess.Actor(71,CampusRole.estudiante,false));
        body(signed(71,"/api/v1/me/cursos/10/asistencias"),401);
        var expired=signed(72,"/api/v1/me/cursos/10/notas"); clock.now=NOW.plusSeconds(300);
        body(expired,401); assertEquals(0,reads);
    }

    @Test void repositoryTimeoutAndCrossedOrUnorderedRowsNeverExposePartialDataOrInternalErrors() throws Exception {
        failure=true; body(signed(71,"/api/v1/me/cursos/10/notas"),503);
        body(signed(71,"/api/v1/me/cursos/10/asistencias"),503);
        failure=false; crossed=true;
        body(signed(71,"/api/v1/me/cursos/10/notas").param("limit","1"),500);
        body(signed(71,"/api/v1/me/cursos/10/asistencias"),500);
        crossed=false; wrongOrder=true; body(signed(71,"/api/v1/me/cursos/10/notas"),500);
    }
    MockHttpServletRequestBuilder signed(long actor,String path) {
        return get(path).header("Authorization","Bearer "+tokens.issue(actor,1).value());
    }
    JsonNode body(MockHttpServletRequestBuilder request,int status) throws Exception {
        var response=mvc.perform(request).andReturn().getResponse(); assertEquals(status,response.getStatus());
        var result=json.readTree(response.getContentAsString());
        if (status==200) assertEquals("no-store",response.getHeader("Cache-Control"));
        else {
            assertEquals(1,result.size()); assertTrue(result.has("detail"));
            for (String forbidden:List.of("PRIVATE_SENTINEL","SELECT","Exception","password","access_token"))
                assertFalse(result.toString().contains(forbidden));
        }
        return result;
    }
}
