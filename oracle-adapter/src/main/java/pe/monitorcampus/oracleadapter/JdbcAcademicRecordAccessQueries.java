package pe.monitorcampus.oracleadapter;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import pe.monitorcampus.application.AcademicRecordAccessQueries;

/** Resolves public student/professor read scope using only the six existing course views. No record SQL. */
public final class JdbcAcademicRecordAccessQueries implements AcademicRecordAccessQueries {
    static final String SCOPE = """
        SELECT u.ID AS ACTOR_USER_ID, c.ID AS CURSO_ID, e.USUARIO_ID AS STUDENT_USER_ID,
               CASE WHEN u.ROL = 'profesor' THEN 1 ELSE 0 END AS ACTOR_ASSIGNED
        FROM MONITOR_IA_V2.V_USUARIOS_CURSOS u
        CROSS JOIN MONITOR_IA_V2.V_CURSOS_LECTURA c
        CROSS JOIN MONITOR_IA_V2.V_ESTUDIANTES_CURSOS e
        JOIN MONITOR_IA_V2.V_USUARIOS_CURSOS student ON student.ID = e.USUARIO_ID
        WHERE u.ID = :actorUserId AND c.ID = :courseId AND e.USUARIO_ID = :studentUserId
          AND u.ESTADO = 'activo' AND student.ESTADO = 'activo' AND student.ROL = 'estudiante'
          AND EXISTS (SELECT 1 FROM MONITOR_IA_V2.V_MATRICULAS_CURSOS m
                      WHERE m.ESTUDIANTE_ID = e.ID AND m.CURSO_ID = c.ID)
          AND ((u.ROL = 'estudiante' AND u.ID = student.ID)
            OR (u.ROL = 'profesor' AND EXISTS (
                SELECT 1 FROM MONITOR_IA_V2.V_PROFESORES_CURSOS p
                JOIN MONITOR_IA_V2.V_ASIGNACIONES_CURSOS a ON a.PROFESOR_ID = p.ID
                WHERE p.USUARIO_ID = u.ID AND a.CURSO_ID = c.ID)))
        FETCH FIRST 2 ROWS ONLY
        """;
    private final NamedParameterJdbcTemplate jdbc;
    public JdbcAcademicRecordAccessQueries(DataSource courseReadDataSource) {
        jdbc=new NamedParameterJdbcTemplate(Objects.requireNonNull(courseReadDataSource));
        jdbc.getJdbcTemplate().setQueryTimeout(10);
    }
    @Override public Optional<Context> resolve(long actor,long course,long student) {
        if (actor<=0 || course<=0 || student<=0) throw new IllegalArgumentException("Invalid academic scope");
        var rows=jdbc.query(SCOPE,Map.of("actorUserId",actor,"courseId",course,"studentUserId",student),(rs,index) -> {
            try {
                long actualActor=rs.getBigDecimal("ACTOR_USER_ID").longValueExact();
                long actualCourse=rs.getBigDecimal("CURSO_ID").longValueExact();
                long actualStudent=rs.getBigDecimal("STUDENT_USER_ID").longValueExact();
                int assigned=rs.getBigDecimal("ACTOR_ASSIGNED").intValueExact();
                if (actualActor!=actor || actualCourse!=course || actualStudent!=student || (assigned!=0 && assigned!=1))
                    throw new IllegalArgumentException();
                return new Context(actualActor,actualCourse,actualStudent,true,assigned==1);
            } catch (RuntimeException invalid) { throw new DataIntegrityViolationException("Invalid academic scope projection"); }
        });
        if (rows.size()>1) throw new DataIntegrityViolationException("Academic scope is ambiguous");
        return rows.stream().findFirst();
    }
}
