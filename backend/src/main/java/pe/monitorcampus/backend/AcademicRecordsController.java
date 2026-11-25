package pe.monitorcampus.backend;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.monitorcampus.application.AcademicRecordPageRequest;

/** Opt-in mapping preparation only. The production security chain always denies these routes. */
@RestController
@Profile("academic-records-preparation")
public class AcademicRecordsController {
    private final AcademicRecordsService service;
    public AcademicRecordsController(AcademicRecordsService service) { this.service=service; }

    @GetMapping("/api/v1/me/cursos/{courseId}/notas")
    public ResponseEntity<?> ownGrades(@PathVariable("courseId") long course,HttpServletRequest request) {
        return response(service.ownGrades(course,page(request)));
    }
    @GetMapping("/api/v1/me/cursos/{courseId}/asistencias")
    public ResponseEntity<?> ownAttendance(@PathVariable("courseId") long course,HttpServletRequest request) {
        return response(service.ownAttendance(course,page(request)));
    }
    @GetMapping("/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas")
    public ResponseEntity<?> assignedGrades(@PathVariable("courseId") long course,
        @PathVariable("studentUserId") long student,HttpServletRequest request) {
        return response(service.assignedGrades(course,student,page(request)));
    }
    @GetMapping("/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/asistencias")
    public ResponseEntity<?> assignedAttendance(@PathVariable("courseId") long course,
        @PathVariable("studentUserId") long student,HttpServletRequest request) {
        return response(service.assignedAttendance(course,student,page(request)));
    }

    private static AcademicRecordPageRequest page(HttpServletRequest request) {
        if (request.getContentLengthLong()>0 || request.getHeader("Transfer-Encoding")!=null)
            throw new IllegalArgumentException("No GET body allowed");
        var parameters=request.getParameterMap();
        for (var entry:parameters.entrySet()) {
            if (!Set.of("afterId","limit").contains(entry.getKey()) || entry.getValue().length!=1
                || entry.getValue()[0]==null || !entry.getValue()[0].matches("[0-9]{1,19}"))
                throw new IllegalArgumentException("Invalid academic pagination parameters");
        }
        return new AcademicRecordPageRequest(Long.parseLong(request.getParameter("afterId")==null?"0":request.getParameter("afterId")),
            Integer.parseInt(request.getParameter("limit")==null?"20":request.getParameter("limit")));
    }
    private static ResponseEntity<?> response(Object body) {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(body);
    }
}
