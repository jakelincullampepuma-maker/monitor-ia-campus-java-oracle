package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.AttendanceQueries;
import pe.monitorcampus.application.GradeQueries;
import pe.monitorcampus.contracts.CourseSummaryV1;
import pe.monitorcampus.contracts.MyCoursesPageV1;
import pe.monitorcampus.contracts.LoginRequest;
import pe.monitorcampus.domain.AttendanceStatus;
import tools.jackson.databind.json.JsonMapper;

/** Wire contract harness, not a Vaadin/Android build or an enabled academic endpoint. */
class ProposedApiCompatibilityTest {
    private final JsonMapper jackson = new JsonMapper();
    private final Gson androidReader = new Gson(); // Same version/default reader as StatusClient.
    private final JsonObject examples = document("api/proposals/examples/academic-read-examples.json");

    @Test void proposedCoursesPreserveWireFieldsLongIdsUtf8AndNullCursorsForBothReaders() {
        var pages = Map.of(
            "coursesFirst", new MyCoursesPageV1(List.of(new CourseSummaryV1(3000000001L, "SYNTH-101", "Curso sintético A", true)), 1, 3000000001L),
            "coursesNext", new MyCoursesPageV1(List.of(new CourseSummaryV1(3000000002L, "SYNTH-102", "Curso sintético B", false)), 1, null),
            "coursesEmpty", new MyCoursesPageV1(List.of(), 20, null));
        for (var entry : pages.entrySet()) {
            String wire = jackson.writeValueAsString(entry.getValue());
            assertEquals(examples.getAsJsonObject(entry.getKey()).get("response"), JsonParser.parseString(wire));
            var mobile = androidReader.fromJson(wire, MyCoursesPageV1.class);
            var web = jackson.readValue(wire, WebPageProjection.class);
            assertEquals(entry.getValue().getLimit(), mobile.getLimit());
            assertEquals(entry.getValue().getNextAfterId(), mobile.getNextAfterId());
            assertEquals(entry.getValue().isHasNext(), mobile.isHasNext());
            assertEquals(mobile.getNextAfterId(), web.nextAfterId());
            assertEquals(mobile.isHasNext(), web.hasNext());
            assertEquals(mobile.getItems().size(), web.items().size());
            for (int i = 0; i < mobile.getItems().size(); i++) {
                assertEquals(entry.getValue().getItems().get(i).getId(), mobile.getItems().get(i).getId());
                assertEquals(mobile.getItems().get(i).getId(), web.items().get(i).id());
                assertEquals(mobile.getItems().get(i).getNombre(), web.items().get(i).nombre());
                assertEquals(mobile.getItems().get(i).isActivo(), web.items().get(i).activo());
            }
        }
    }

    @Test void gradeExamplesMatchTheProposedProjectionAndInternalNullableDecimalRules() {
        var schema = recordSchemas().getAsJsonObject("GradeSummaryV1");
        for (var element : examples.getAsJsonObject("gradesNullable").getAsJsonObject("response").getAsJsonArray("items")) {
            var item = element.getAsJsonObject();
            assertEquals(schema.getAsJsonObject("properties").keySet(), item.keySet());
            var value = item.get("nota").isJsonNull() ? null : item.get("nota").getAsBigDecimal();
            var row = new GradeQueries.Grade(item.get("id").getAsLong(), item.get("evaluacionId").getAsLong(), 10, 71, value);
            assertEquals(value, row.nota());
        }
        assertTrue(examples.getAsJsonObject("gradesNullable").getAsJsonObject("response").getAsJsonArray("items").get(0).getAsJsonObject().get("nota").isJsonNull());
    }

    @Test void attendanceExamplesMatchAllExactStatesAndOmitInternalAndBiometricFields() {
        var schema = recordSchemas().getAsJsonObject("AttendanceSummaryV1");
        var seen = new java.util.HashSet<String>();
        for (var element : examples.getAsJsonObject("attendanceStates").getAsJsonObject("response").getAsJsonArray("items")) {
            var item = element.getAsJsonObject();
            assertEquals(schema.getAsJsonObject("properties").keySet(), item.keySet());
            var state = AttendanceStatus.valueOf(item.get("estado").getAsString());
            new AttendanceQueries.Attendance(item.get("id").getAsLong(), item.get("sesionId").getAsLong(), 10, 71, state);
            seen.add(state.name());
        }
        assertEquals(Set.of("PRESENTE", "TARDANZA", "AUSENTE", "TARDE"), seen);
        assertEquals(seen, androidReader.fromJson(schema.getAsJsonObject("properties").getAsJsonObject("estado").get("enum"), Set.class));
    }

    @Test void proposedErrorExamplesMatchTheActualSanitizedHandlers() {
        var handler = new AcademicApiExceptionHandler();
        var coursesRequest = new org.springframework.mock.web.MockHttpServletRequest("GET","/api/v1/me/cursos");
        var responses = Map.of("invalidPage", handler.invalidPage(), "unauthenticated", handler.unauthenticated(),
            "forbidden", handler.forbidden(), "unexpected", handler.unexpected(coursesRequest), "unavailable", handler.unavailable(coursesRequest),
            "identityUnavailable", handler.identityUnavailable());
        for (var entry : responses.entrySet()) {
            var expected = examples.getAsJsonObject("errors").getAsJsonObject(entry.getKey());
            assertEquals(expected.get("status").getAsInt(), entry.getValue().getStatusCode().value());
            assertEquals(expected.get("body"), JsonParser.parseString(jackson.writeValueAsString(entry.getValue().getBody())));
        }
    }

    @Test void proposedExamplesAreLabeledAndSharedDtosRemainJava17Bytecode() throws Exception {
        assertEquals("SYNTHETIC_PROPOSAL_NOT_PUBLISHED", examples.get("status").getAsString());
        for (var type : List.of(CourseSummaryV1.class, MyCoursesPageV1.class, LoginRequest.class)) {
            try (var input = new DataInputStream(type.getResourceAsStream(type.getSimpleName() + ".class"))) {
                assertEquals(0xCAFEBABE, input.readInt());
                input.readUnsignedShort();
                assertEquals(61, input.readUnsignedShort(), "Shared DTO must not require Java 21 on Android");
            }
        }
    }

    private JsonObject recordSchemas() {
        return document("api/proposals/academic-records-v1.openapi.json").getAsJsonObject("components").getAsJsonObject("schemas");
    }

    private static JsonObject document(String relative) {
        try {
            Path root = Path.of("").toAbsolutePath();
            while (root != null && !Files.isDirectory(root.resolve("api/proposals"))) root = root.getParent();
            if (root == null) throw new IllegalStateException("Repository API proposals not found");
            return JsonParser.parseString(Files.readString(root.resolve(relative))).getAsJsonObject();
        } catch (java.io.IOException failure) { throw new IllegalStateException("Cannot read offline API fixture"); }
    }

    // Proposed consumer projection only. No web/Android production source or shared DTO is changed.
    record WebCourseProjection(long id, String codigo, String nombre, boolean activo) { }
    record WebPageProjection(List<WebCourseProjection> items, int limit, boolean hasNext, Long nextAfterId) { }
}
