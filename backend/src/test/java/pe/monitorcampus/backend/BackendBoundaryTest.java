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
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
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
    @Test void academicApiIsNotAccidentallyExposed() throws Exception { assertEquals(401,get("/api/cursos").statusCode()); }
    @Test void defaultStartupHasNoDatabase() { assertEquals(0,context.getBeansOfType(DataSource.class).size()); }
    @Test void noDefaultLoginOrMlBeans() throws Exception {
        assertEquals(401,get("/api/users/me").statusCode());
        assertEquals(401,get("/api/v1/models").statusCode());
    }
}
