package pe.monitorcampus.oracleadapter;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import pe.monitorcampus.application.CourseQueries;

/** Internal read adapter for the 38-table schema; does not expose an HTTP endpoint. */
public final class JdbcCourseQueries implements CourseQueries {
    static final String VISIBLE_COURSES = """
        SELECT c.ID, c.CODIGO, c.NOMBRE, c.ACTIVO
        FROM MONITOR_IA_V2.V_CURSOS_LECTURA c
        WHERE EXISTS (
            SELECT 1 FROM MONITOR_IA_V2.V_USUARIOS_CURSOS u
            WHERE u.ID = :actorUserId AND u.ESTADO = 'activo'
              AND (
                u.ROL = 'admin'
                OR (u.ROL = 'estudiante' AND EXISTS (
                    SELECT 1 FROM MONITOR_IA_V2.V_ESTUDIANTES_CURSOS e
                    JOIN MONITOR_IA_V2.V_MATRICULAS_CURSOS m ON m.ESTUDIANTE_ID = e.ID
                    WHERE e.USUARIO_ID = u.ID AND m.CURSO_ID = c.ID
                ))
                OR (u.ROL = 'profesor' AND EXISTS (
                    SELECT 1 FROM MONITOR_IA_V2.V_PROFESORES_CURSOS p
                    JOIN MONITOR_IA_V2.V_ASIGNACIONES_CURSOS a ON a.PROFESOR_ID = p.ID
                    WHERE p.USUARIO_ID = u.ID AND a.CURSO_ID = c.ID
                ))
              )
        )
        ORDER BY c.ID
        """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCourseQueries(DataSource dataSource) {
        this.jdbc = new NamedParameterJdbcTemplate(Objects.requireNonNull(dataSource));
    }

    @Override
    public List<Course> visibleTo(long authenticatedUserId) {
        if (authenticatedUserId <= 0) {
            throw new IllegalArgumentException("An authenticated server-side user ID is required");
        }
        return List.copyOf(jdbc.query(VISIBLE_COURSES, Map.of("actorUserId", authenticatedUserId),
            (rs, row) -> new Course(rs.getLong("ID"), rs.getString("CODIGO"),
                rs.getString("NOMBRE"), rs.getBoolean("ACTIVO"))));
    }
}
