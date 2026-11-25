package pe.monitorcampus.web.preview;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Synthetic, read-only presentation fixtures from the reference; never API DTOs. */
public final class DemoCatalog {
    public record Course(String id, String code, String name, String teacher, String photo,
                         int progress, int students, String schedule, String description) {}
    private static final List<Course> COURSES = List.of(
        new Course("java","DEV-204","Programación Java","María Torres","java",72,32,
                "Mar · 17:00–18:30 · LAB-04","Fundamentos, orientación a objetos y patrones para construir software sólido."),
        new Course("oracle","DB-310","Base de Datos Oracle","Diego Salazar","database",58,28,
                "Mié · 18:00–19:30 · LAB-02","Modelado relacional, consultas SQL y administración de bases de datos."),
        new Course("web","WEB-201","Desarrollo Web","Laura Benites","web",84,35,
                "Vie · 15:00–16:30 · LAB-03","Interfaces accesibles, desarrollo responsive y aplicaciones web."),
        new Course("ia","IA-420","Inteligencia Artificial","Marco Vega","ai",46,30,
                "Vie · 19:00–20:30 · Virtual","Introducción a modelos de aprendizaje y evaluación responsable de resultados."));
    private DemoCatalog() {}
    public static List<Course> courses(PreviewRole role) {
        return role == PreviewRole.TEACHER ? COURSES.subList(0,1) : COURSES;
    }
    public static List<Course> search(PreviewRole role, String query, boolean active) {
        var normalized = query.toLowerCase(Locale.ROOT);
        return courses(role).stream().filter(c -> active && (c.name+" "+c.code).toLowerCase(Locale.ROOT).contains(normalized)).toList();
    }
    public static Optional<Course> course(PreviewRole role, String id) {
        return courses(role).stream().filter(c -> c.id.equals(id)).findFirst();
    }
}
