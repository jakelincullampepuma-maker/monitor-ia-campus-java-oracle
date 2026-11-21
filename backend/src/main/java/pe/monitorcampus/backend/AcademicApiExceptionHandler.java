package pe.monitorcampus.backend;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.domain.CourseAccess;

/** Scoped to the proposed courses controller; status and other contracts are unaffected. */
@RestControllerAdvice(assignableTypes = MyCoursesController.class)
@Profile("academic-courses")
public class AcademicApiExceptionHandler {
    @ExceptionHandler(AcademicAuthenticationRequired.class)
    ResponseEntity<Map<String, String>> unauthenticated() {
        return AcademicErrorResponses.error(401, "Identidad académica autenticada requerida.");
    }

    @ExceptionHandler({CourseAccess.Denied.class, AccessDeniedException.class})
    ResponseEntity<Map<String, String>> forbidden() {
        return AcademicErrorResponses.error(403, "Acceso académico no autorizado.");
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, String>> invalidPage() {
        return AcademicErrorResponses.error(400, "Filtros o paginación no válidos.");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Map<String, String>> unavailable() {
        return AcademicErrorResponses.error(503, "Consulta de cursos temporalmente no disponible.");
    }

    @ExceptionHandler(AcademicIdentityUnavailable.class)
    ResponseEntity<Map<String, String>> identityUnavailable() {
        return AcademicErrorResponses.error(503, "Servicio de identidad temporalmente no disponible.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> unexpected() {
        return AcademicErrorResponses.error(500, "No se pudo completar la consulta de cursos.");
    }
}
