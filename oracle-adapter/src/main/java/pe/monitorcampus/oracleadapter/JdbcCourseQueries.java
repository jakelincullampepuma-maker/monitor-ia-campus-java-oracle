package pe.monitorcampus.oracleadapter;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import pe.monitorcampus.application.CourseQueries;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.CoursePageRequest;
import pe.monitorcampus.application.PagedCourseQueries;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;

/** Internal read adapter for the 38-table schema; does not expose an HTTP endpoint. */
public final class JdbcCourseQueries implements PagedCourseQueries, AcademicActorQueries {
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

    @Override
    public Optional<CourseAccess.Actor> findByUserId(long authenticatedUserId) {
        requireIdentity(authenticatedUserId);
        var actors = jdbc.query("""
            SELECT ID, ROL, ESTADO FROM MONITOR_IA_V2.V_USUARIOS_CURSOS WHERE ID = :actorUserId
            """, Map.of("actorUserId", authenticatedUserId), (rs, row) -> {
                CampusRole role;
                try { role = CampusRole.valueOf(rs.getString("ROL")); }
                catch (IllegalArgumentException | NullPointerException unknownRole) { role = null; }
                return new CourseAccess.Actor(rs.getLong("ID"), role, "activo".equals(rs.getString("ESTADO")));
            });
        if (actors.size() > 1) throw new IllegalStateException("Academic identity is not unique");
        return actors.stream().findFirst();
    }

    @Override
    public List<Course> visibleTo(long authenticatedUserId, CoursePageRequest page) {
        requireIdentity(authenticatedUserId);
        Objects.requireNonNull(page);
        // Reuse the original six-view access query. Pagination and filters remain in the database.
        // The extra live role check prevents the legacy admin branch from widening this use case,
        // including when authorization attributes change after findByUserId.
        String sql = "SELECT c.ID, c.CODIGO, c.NOMBRE, c.ACTIVO FROM (\n" + VISIBLE_COURSES + "\n) c\n" + """
            WHERE c.ID > :afterId
              AND EXISTS (
                SELECT 1 FROM MONITOR_IA_V2.V_USUARIOS_CURSOS actor
                WHERE actor.ID = :actorUserId AND actor.ESTADO = 'activo'
                  AND actor.ROL IN ('estudiante', 'profesor')
              )
            """ + (page.activo() == null ? "" : "AND c.ACTIVO = :activo\n") + """
            ORDER BY c.ID ASC FETCH FIRST :fetchLimit ROWS ONLY
            """;
        var parameters = new LinkedHashMap<String, Object>();
        parameters.put("actorUserId", authenticatedUserId);
        parameters.put("afterId", page.afterId());
        parameters.put("fetchLimit", page.fetchLimit());
        if (page.activo() != null) parameters.put("activo", page.activo());
        return List.copyOf(jdbc.query(sql, parameters, (rs, row) -> new Course(
            rs.getLong("ID"), rs.getString("CODIGO"), rs.getString("NOMBRE"), rs.getBoolean("ACTIVO"))));
    }

    private static void requireIdentity(long authenticatedUserId) {
        if (authenticatedUserId <= 0)
            throw new IllegalArgumentException("An authenticated server-side user ID is required");
    }
}
