package pe.monitorcampus.backend;
import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import pe.monitorcampus.application.CourseQueries;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("preparation")
class BackendBoundaryTest {
    @LocalServerPort int port;
    @Autowired ApplicationContext context;
    HttpResponse<String> get(String path) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).GET().build(),HttpResponse.BodyHandlers.ofString());
    }
    @Test void statusIsExplicitlyPreparationAndFeaturesOff() throws Exception {
        var response=get("/api/v1/status"); assertEquals(200,response.statusCode());
        assertTrue(response.body().contains("PREPARATION")); assertTrue(response.body().contains("\"modelsEnabled\":false"));
        assertFalse(response.body().contains("password"));
    }
    @Test void academicApiIsNotAccidentallyExposed() throws Exception {
        for (String path : new String[]{"/api/cursos", "/api/v1/cursos", "/api/v1/me/cursos", "/api/v1/me/cursos?userId=999", "/api/v1/usuarios", "/api/v1/estudiantes",
            "/api/v1/profesores", "/api/v1/matriculas", "/api/v1/notas", "/api/v1/asistencias",
            "/api/v1/me/notas", "/api/v1/me/asistencias",
            "/api/v1/me/cursos/10/notas", "/api/v1/me/cursos/10/asistencias",
            "/api/v1/cursos/10/estudiantes/71/notas", "/api/v1/cursos/10/estudiantes/71/asistencias",
            "/api/v1/auth/login", "/api/v1/biometria", "/api/v1/emoscan", "/api/v1/chatbot", "/api/v1/oracle"})
            assertEquals(401, get(path).statusCode(), path);
        var tokens = pe.monitorcampus.backend.security.AuthTestSupport.tokens(
            java.time.Clock.fixed(pe.monitorcampus.backend.security.AuthTestSupport.NOW, java.time.ZoneOffset.UTC));
        var signedRequest = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1/me/cursos"))
            .header("Authorization","Bearer "+tokens.issue(71,1).value()).GET().build();
        assertEquals(401,HttpClient.newHttpClient().send(signedRequest,HttpResponse.BodyHandlers.ofString()).statusCode());
    }
    @Test void defaultStartupHasNoDatabase() {
        assertEquals(0,context.getBeansOfType(DataSource.class).size());
        assertEquals(0,context.getBeansOfType(CourseQueries.class).size());
        assertEquals(0,context.getBeansOfType(MyCoursesController.class).size());
        assertTrue(context.getBeansOfType(AcademicRecordsController.class).isEmpty());
        assertTrue(context.getBeansOfType(AcademicRecordsService.class).isEmpty());
        assertTrue(context.getBeansOfType(pe.monitorcampus.oracleadapter.JdbcAcademicAuthQueries.class).isEmpty());
        assertEquals(0,context.getBeansOfType(pe.monitorcampus.application.AuthenticatedActorProvider.class).size());
        for (Class<?> type : new Class<?>[]{pe.monitorcampus.application.ReadGrades.class,
            pe.monitorcampus.application.ReadAttendance.class, pe.monitorcampus.application.AcademicReadAuthorizer.class,
            pe.monitorcampus.application.GradeQueries.class, pe.monitorcampus.application.AttendanceQueries.class,
            pe.monitorcampus.application.AcademicRecordAccessQueries.class})
            assertTrue(context.getBeansOfType(type).isEmpty(), type.getSimpleName());
        for (Class<?> type : new Class<?>[]{pe.monitorcampus.application.auth.LoginAcademic.class,
            pe.monitorcampus.application.auth.AuthenticateAcademicToken.class,
            pe.monitorcampus.application.auth.AcademicCredentials.class,
            pe.monitorcampus.application.auth.CredentialStateQueries.class,
            pe.monitorcampus.application.auth.LoginAttemptGate.class,
            pe.monitorcampus.backend.security.Rs256AcademicTokens.class,
            pe.monitorcampus.backend.security.BCryptAcademicPasswordVerifier.class,
            pe.monitorcampus.backend.security.AcademicLoginFacade.class,
            pe.monitorcampus.backend.security.AcademicLoginHttpHandler.class,
            pe.monitorcampus.backend.security.AcademicAuthenticationPreparation.class,
            pe.monitorcampus.backend.security.ExternalJwtKeyLoader.class,
            pe.monitorcampus.backend.security.ExternalJwtKeySource.class,
            pe.monitorcampus.backend.security.PrivateJwtKeyFile.class,
            pe.monitorcampus.backend.security.JwtSigningConfiguration.class,
            pe.monitorcampus.backend.security.SharedLoginAttemptStore.class,
            pe.monitorcampus.application.auth.SharedLoginBudgetBackend.class,
            pe.monitorcampus.backend.security.VerifiedAcademicContextFilter.class})
            assertTrue(context.getBeansOfType(type).isEmpty(), type.getSimpleName());
        for (Class<?> type : new Class<?>[]{pe.monitorcampus.application.identity.VerifiedAcademicActorProvider.class,
            pe.monitorcampus.application.identity.VerifiedSessionSource.class, pe.monitorcampus.application.identity.AcademicIdentityLinks.class,
            pe.monitorcampus.application.identity.SessionStateQueries.class})
            assertTrue(context.getBeansOfType(type).isEmpty(), type.getSimpleName());
    }
    @Test void noDefaultLoginOrMlBeans() throws Exception {
        assertEquals(401,get("/api/users/me").statusCode());
        assertEquals(401,get("/api/v1/models").statusCode());
    }
}
