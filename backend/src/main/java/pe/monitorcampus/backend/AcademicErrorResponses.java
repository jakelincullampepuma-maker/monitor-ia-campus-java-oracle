package pe.monitorcampus.backend;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.ResponseEntity;

/** Existing detail-only error contract. No exception messages, SQL, identities, or credentials. */
final class AcademicErrorResponses {
    private AcademicErrorResponses() { }

    static ResponseEntity<Map<String, String>> error(int status, String detail) {
        return ResponseEntity.status(status).body(Map.of("detail", detail));
    }

    static void authenticationPending(HttpServletResponse response) throws IOException {
        write(response, 401, "Autenticación Java pendiente de implementar.");
    }

    static void denied(HttpServletResponse response) throws IOException {
        write(response, 403, "Acceso académico no autorizado.");
    }

    private static void write(HttpServletResponse response, int status, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        // Only the fixed messages above can reach this writer.
        response.getWriter().write("{\"detail\":\"" + detail + "\"}");
    }
}
