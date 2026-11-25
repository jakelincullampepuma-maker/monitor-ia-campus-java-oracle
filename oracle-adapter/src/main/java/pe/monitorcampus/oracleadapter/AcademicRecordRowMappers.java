package pe.monitorcampus.oracleadapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.RowMapper;
import pe.monitorcampus.application.AttendanceQueries;
import pe.monitorcampus.application.GradeQueries;
import pe.monitorcampus.domain.AttendanceStatus;

/**
 * Unregistered mapping preparation, without SQL or a DataSource. These are proposed result aliases,
 * not approved view columns. USUARIO_ID must be the student's academic user ID, never profile ID.
 * Future queries must independently recheck authorization and bound/order rows in SQL.
 */
public final class AcademicRecordRowMappers {
    private AcademicRecordRowMappers() { }

    public static RowMapper<GradeQueries.Grade> grades() {
        return (row, index) -> {
            try {
                return new GradeQueries.Grade(id(row, "ID"), id(row, "EVALUACION_ID"),
                    id(row, "CURSO_ID"), id(row, "USUARIO_ID"), row.getBigDecimal("NOTA"));
            } catch (SQLException | RuntimeException invalid) { throw invalidProjection(); }
        };
    }

    public static RowMapper<AttendanceQueries.Attendance> attendance() {
        return (row, index) -> {
            try {
                return new AttendanceQueries.Attendance(id(row, "ID"), id(row, "SESION_ID"),
                    id(row, "CURSO_ID"), id(row, "USUARIO_ID"), AttendanceStatus.valueOf(row.getString("ESTADO")));
            } catch (SQLException | RuntimeException invalid) { throw invalidProjection(); }
        };
    }

    private static long id(ResultSet row, String alias) throws SQLException {
        var value = row.getBigDecimal(alias);
        if (value == null) throw invalidProjection();
        long id = value.longValueExact();
        if (id <= 0) throw invalidProjection();
        return id;
    }

    private static DataIntegrityViolationException invalidProjection() {
        // Never attach driver messages, SQL, values or the original exception to the public cause chain.
        return new DataIntegrityViolationException("Invalid academic record projection");
    }
}
