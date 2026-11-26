package pe.monitorcampus.integration;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.data.RemoteCampusDataSource;
import pe.monitorcampus.web.api.AcademicAuthentication;
import pe.monitorcampus.web.api.AcademicBackend;
import pe.monitorcampus.web.api.AcademicRecordsBackend;
import static org.junit.jupiter.api.Assertions.*;

/** Loopback-only HTTP consumer probes. The server serves synthetic contract fixtures, NOT login/JWT
 * authentication. Tests asserting a mismatch document incompatibility, never a successful integration.
 * Android Activities/SDK are not compiled here. Production security is not altered.
 */
class PublishedClientsHttpContractTest {
    static final String LOGIN = "{\"access_token\":\"SYNTHETIC_NOT_A_JWT\",\"token_type\":\"bearer\",\"expires_in\":300,\"rol\":\"estudiante\"}";
    static final String COURSES = "{\"items\":[{\"id\":11,\"codigo\":\"SYN-11\",\"nombre\":\"Curso sintetico\",\"activo\":true}],\"limit\":1,\"hasNext\":true,\"nextAfterId\":11}";
    static final String GRADES = "{\"items\":[{\"id\":1,\"evaluacionId\":21,\"nota\":null}],\"limit\":20,\"hasNext\":false,\"nextAfterId\":null}";
    static final String ATTENDANCE = "{\"items\":[{\"id\":1,\"sesionId\":31,\"estado\":\"TARDE\"},{\"id\":2,\"sesionId\":32,\"estado\":\"TARDANZA\"}],\"limit\":20,\"hasNext\":false,\"nextAfterId\":null}";
    HttpServer server;
    static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    String origin;
    volatile String forcedResponse, lastPath;
    volatile int forcedStatus;
    final Gson gson = new Gson();

    @BeforeEach void loopbackFixtures() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastPath = exchange.getRequestURI().getPath();
            String response = forcedResponse;
            int status = forcedStatus == 0 ? 200 : forcedStatus;
            if (response == null) {
                response = switch (lastPath) {
                    case "/api/v1/auth/login" -> LOGIN;
                    case "/api/v1/me/cursos" -> COURSES;
                    case "/api/v1/me/cursos/11/notas" -> GRADES;
                    case "/api/v1/me/cursos/11/asistencias" -> ATTENDANCE;
                    default -> null;
                };
                if (response == null) { status = 404; response = "{\"detail\":\"Ruta no propuesta.\"}"; }
            }
            exchange.getRequestBody().readAllBytes();
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(status, bytes.length);
            try (var output = exchange.getResponseBody()) { output.write(bytes); }
            exchange.close();
        });
        server.start();
        origin = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }
    @AfterEach void stop() { server.stop(0); }

    @Test void proposedHttpFixturesMatchCurrentI1PathsAndVaadinReadTypes() throws Exception {
        Path root = Path.of(System.getProperty("integration.repo"));
        var auth = JsonParser.parseString(Files.readString(root.resolve("api/proposals/auth-v1.openapi.json"))).getAsJsonObject();
        var courses = JsonParser.parseString(Files.readString(root.resolve("api/proposals/my-courses-v1.openapi.json"))).getAsJsonObject();
        var records = JsonParser.parseString(Files.readString(root.resolve("api/proposals/academic-records-v1.openapi.json"))).getAsJsonObject();
        assertTrue(auth.getAsJsonObject("paths").has("/api/v1/auth/login"));
        assertTrue(courses.getAsJsonObject("paths").has("/api/v1/me/cursos"));
        assertEquals(4, records.getAsJsonObject("paths").size());
        var page = gson.fromJson(get("api/v1/me/cursos?limit=1"), AcademicBackend.CoursePage.class);
        assertEquals(11, page.items().get(0).id()); assertTrue(page.items().get(0).activo());
        assertTrue(page.hasNext()); assertEquals(11L, page.nextAfterId());
        AcademicRecordsBackend.Page<AcademicRecordsBackend.Grade> grades = gson.fromJson(get("api/v1/me/cursos/11/notas"),
            new TypeToken<AcademicRecordsBackend.Page<AcademicRecordsBackend.Grade>>() {}.getType());
        assertNull(grades.items().get(0).nota()); assertNull(grades.nextAfterId());
        AcademicRecordsBackend.Page<AcademicRecordsBackend.Attendance> attendance = gson.fromJson(get("api/v1/me/cursos/11/asistencias"),
            new TypeToken<AcademicRecordsBackend.Page<AcademicRecordsBackend.Attendance>>() {}.getType());
        assertEquals(List.of(AcademicRecordsBackend.AttendanceState.TARDE, AcademicRecordsBackend.AttendanceState.TARDANZA),
            attendance.items().stream().map(AcademicRecordsBackend.Attendance::estado).toList());
    }

    @Test void androidPublishedRoutesDoNotMatchTheV1Contract() {
        var android = new RemoteCampusDataSource(origin);
        assertThrows(IOException.class, () -> android.autenticar("synthetic.fixture", "synthetic-input-only"));
        assertEquals("/api/auth/login", lastPath);
        assertThrows(IOException.class, () -> android.obtenerCursos(null));
        assertEquals("/api/v1/cursos", lastPath);
        assertThrows(IOException.class, () -> android.obtenerNotas(null, null));
        assertEquals("/api/v1/notas/me", lastPath);
        assertThrows(IOException.class, () -> android.obtenerAsistencias(null, null));
        assertEquals("/api/v1/asistencias/me", lastPath);
        assertThrows(IOException.class, () -> android.obtenerNotas(null, "71"));
        assertEquals("/api/v1/notas/71", lastPath);
        assertThrows(IOException.class, () -> android.obtenerAsistencias(null, "71"));
        assertEquals("/api/v1/asistencias/71", lastPath);
    }

    @Test void fixingOnlyAndroidLoginPathWouldStillLoseTheTokenAndExpiry() throws Exception {
        // Shape probe only: serve v1 JSON at the legacy URL to isolate the independent mapping defect.
        forcedResponse = LOGIN;
        var user = new RemoteCampusDataSource(origin).autenticar("synthetic.fixture", "synthetic-input-only");
        assertNotNull(user); assertNull(user.getToken()); assertNull(user.getNombreCompleto());
        assertEquals("estudiante", user.getRol());
    }

    @Test void fixingOnlyAndroidCoursePathWouldStillFailOnPageInsteadOfArray() {
        forcedResponse = COURSES;
        assertThrows(JsonSyntaxException.class, () -> new RemoteCampusDataSource(origin).obtenerCursos(null));
    }

    @Test void vaadinAccessNeedsAnExplicitSnakeCaseMappingBeforeHttpWiring() throws Exception {
        var json = JsonParser.parseString(post("api/v1/auth/login")).getAsJsonObject();
        var naive = gson.fromJson(json, AcademicAuthentication.Access.class);
        assertNull(naive.accessToken()); assertEquals(0, naive.expiresIn());
        var mapped = new AcademicAuthentication.Access(json.get("access_token").getAsString(),
            json.get("token_type").getAsString(), json.get("expires_in").getAsInt(), json.get("rol").getAsString());
        assertEquals("bearer", mapped.tokenType()); assertEquals(300, mapped.expiresIn());
        assertFalse(mapped.toString().contains(mapped.accessToken()));
    }

    @Test void androidPublishedFallbackCanHide503AsSyntheticSuccess() throws Exception {
        forcedStatus = 503; forcedResponse = "{\"detail\":\"Servicio no disponible.\"}";
        var repository = new CampusRepository();
        try {
            repository.setRemoteDataSource(new RemoteCampusDataSource(origin));
            assertFalse(repository.getCursos(null).isEmpty());
            assertTrue(repository.isUltimoLlamadoFueFallback());
            assertTrue(repository.isModoDemoActivo());
        } finally { repository.shutdown(); }
    }

    @Test void androidDoesNotFallbackOn401Or403() {
        var repository = new CampusRepository();
        try {
            repository.setRemoteDataSource(new RemoteCampusDataSource(origin));
            for (int status : new int[]{401, 403}) {
                forcedStatus = status; forcedResponse = "{\"detail\":\"Acceso denegado.\"}";
                assertThrows(SecurityException.class, () -> repository.getCursos(null));
                assertFalse(repository.isUltimoLlamadoFueFallback());
            }
        } finally { repository.shutdown(); }
    }

    String get(String path) throws Exception { return send(path, false); }
    String post(String path) throws Exception { return send(path, true); }
    String send(String path, boolean post) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(origin + path)).timeout(Duration.ofSeconds(2));
        if (post) request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(
            "{\"identificador\":\"synthetic.fixture\",\"password\":\"synthetic-input-only\",\"recordarme\":false}"));
        var response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        return response.body();
    }
}
