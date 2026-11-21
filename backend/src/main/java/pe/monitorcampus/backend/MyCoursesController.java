package pe.monitorcampus.backend;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.monitorcampus.application.CoursePageRequest;
import pe.monitorcampus.contracts.MyCoursesPageV1;

/** Offline preparation only. SecurityConfiguration continues to deny all academic routes. */
@RestController
@Profile("academic-courses")
public class MyCoursesController {
    private static final Set<String> PARAMETERS = Set.of("afterId", "limit", "activo");
    private final MyCoursesService service;

    public MyCoursesController(MyCoursesService service) { this.service = service; }

    @GetMapping("/api/v1/me/cursos")
    public MyCoursesPageV1 list(@RequestParam(name = "afterId", defaultValue = "0") long afterId,
        @RequestParam(name = "limit", defaultValue = "20") int limit,
        @RequestParam(name = "activo", required = false) Boolean activo, HttpServletRequest request) {
        if (request.getContentLengthLong() > 0 || request.getHeader("Transfer-Encoding") != null)
            throw new IllegalArgumentException("A courses GET request must not contain a body");
        for (var parameter : request.getParameterMap().entrySet()) {
            if (!PARAMETERS.contains(parameter.getKey()) || parameter.getValue().length != 1)
                throw new IllegalArgumentException("Only unambiguous course pagination filters are accepted");
            String value = parameter.getValue()[0];
            boolean valid = "activo".equals(parameter.getKey())
                ? "true".equals(value) || "false".equals(value)
                : value != null && value.matches("[0-9]+");
            if (!valid) throw new IllegalArgumentException("Only explicit decimal cursors/limits and true/false filters are accepted");
        }
        return service.list(new CoursePageRequest(afterId, limit, activo));
    }
}
