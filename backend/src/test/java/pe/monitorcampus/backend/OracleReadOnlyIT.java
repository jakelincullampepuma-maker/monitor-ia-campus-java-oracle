package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pe.monitorcampus.application.CourseQueries;

/** Explicit live check. No HTTP listener, fixtures, DDL or DML. Never part of ordinary mvn verify. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("oracle")
@EnabledIfEnvironmentVariable(named = "ORACLE_RUN_READ_ONLY_CHECKS", matches = "true")
class OracleReadOnlyIT {
    private static final Set<String> ALLOWED = Set.of(
        "V_USUARIOS_CURSOS", "V_ESTUDIANTES_CURSOS", "V_PROFESORES_CURSOS",
        "V_CURSOS_LECTURA", "V_MATRICULAS_CURSOS", "V_ASIGNACIONES_CURSOS");
    private static final List<String> DENIED = List.of(
        "ALEMBIC_VERSION", "ASISTENCIAS", "AUDITORIA", "CAMPUS_DATASETS", "CAMPUS_EVALUACION_TEMA",
        "CAMPUS_EXAMEN_AUTORIZACION", "CAMPUS_EXAMEN_CONSENTIMIENTO", "CAMPUS_EXPERIMENTOS",
        "CAMPUS_EXPRESIONES_SINTETICAS", "CAMPUS_HORARIOS", "CAMPUS_INCIDENCIAS", "CAMPUS_MATERIALES",
        "CAMPUS_MODEL_VERSIONS", "CAMPUS_RECOMENDACION_FEEDBACK", "CAMPUS_RESULTADOS_INFERENCIA",
        "CAMPUS_TEMAS", "CAMPUS_TRANSCRIPCIONES", "CHAT_HISTORIAL", "CHATBOT_PROACTIVE_ACTIONS",
        "CHATBOT_PROACTIVE_AUDIT", "CHATBOT_PROACTIVE_NOTIFICATIONS", "CHATBOT_PROACTIVE_PREFERENCES",
        "CHATBOT_PROACTIVE_WORKER", "CONSENTIMIENTOS_EMOSCAN_PERSONAL", "CONSENTIMIENTOS_EXPRESIONES",
        "EMOSCAN_HISTORIAL", "EVALUACIONES", "METRICAS_MODELO", "NOTAS", "PREDICCIONES", "ROSTROS", "SESIONES_CLASE",
        "USUARIOS", "ESTUDIANTES", "PROFESORES", "CURSOS", "MATRICULAS", "ASIGNACIONES_PROFESOR");

    @Autowired DataSource dataSource;

    @Test void springJdbcSessionUsesExpectedPdbIdentityAndTls() throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (var rs = statement.executeQuery("""
                SELECT SYS_CONTEXT('USERENV', 'CON_NAME'), SYS_CONTEXT('USERENV', 'SESSION_USER'),
                       SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA'), SYS_CONTEXT('USERENV', 'NETWORK_PROTOCOL'),
                       SYS_CONTEXT('USERENV', 'TLS_VERSION'), SESSIONTIMEZONE FROM DUAL
                """)) {
                assertTrue(rs.next());
                assertEquals("FREEPDB1", rs.getString(1));
                String expectedUser = System.getenv("ORACLE_DB_USER").toUpperCase(Locale.ROOT);
                assertEquals(expectedUser, rs.getString(2));
                assertEquals(expectedUser, rs.getString(3));
                assertEquals("tcps", rs.getString(4).toLowerCase(Locale.ROOT));
                String tlsVersion = rs.getString(5);
                assertTrue(tlsVersion != null && Set.of("1.2", "1.3", "TLSv1.2", "TLSv1.3", "TLS 1.2", "TLS 1.3").contains(tlsVersion),
                    () -> "TLS 1.2 or 1.3 required; Oracle TLS_VERSION=<" + tlsVersion + ">");
                // Observe the existing offset/region; this read-only check must not set it.
                String sessionTimeZone = rs.getString(6);
                assertTrue(sessionTimeZone != null && !sessionTimeZone.isBlank(),
                    "Oracle SESSIONTIMEZONE must be available without changing the session");
                assertTrue(connection.getMetaData().getDatabaseProductName().contains("Oracle"));
            }
        }
    }

    @Test void privilegesAreExactlyTheReviewedReadOnlyGrants() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertEquals(Set.of("CREATE SESSION"), strings(connection, "SELECT PRIVILEGE FROM SESSION_PRIVS"));
            assertTrue(strings(connection, "SELECT PRIVILEGE FROM USER_SYS_PRIVS WHERE ADMIN_OPTION = 'YES'").isEmpty());
            assertTrue(strings(connection, "SELECT PRIVILEGE FROM SESSION_SCHEMA_PRIVS").isEmpty(), "No schema-wide privileges");
            assertTrue(strings(connection, "SELECT PRIVILEGE FROM USER_SCHEMA_PRIVS").isEmpty());
            assertTrue(strings(connection, "SELECT GRANTED_ROLE FROM USER_ROLE_PRIVS").isEmpty(), "No granted roles, including non-default roles");
            assertTrue(strings(connection, "SELECT ROLE FROM SESSION_ROLES").isEmpty());
            assertTrue(strings(connection, "SELECT OBJECT_NAME FROM USER_OBJECTS").isEmpty(), "Application account owns no objects");
            var actual = new HashSet<String>();
            try (var statement = connection.createStatement()) {
                statement.setQueryTimeout(10);
                try (var rs = statement.executeQuery("SELECT OWNER, TABLE_NAME, PRIVILEGE, GRANTABLE FROM USER_TAB_PRIVS_RECD")) {
                    while (rs.next()) {
                        assertEquals("MONITOR_IA_V2", rs.getString(1), "Unexpected direct grant owner");
                        assertEquals("SELECT", rs.getString(3));
                        assertEquals("NO", rs.getString(4));
                        actual.add(rs.getString(2));
                    }
                }
            }
            assertEquals(ALLOWED, actual);
            // USER_TAB_PRIVS_RECD excludes column grants; check those separately.
            assertTrue(strings(connection, "SELECT TABLE_NAME FROM USER_COL_PRIVS_RECD").isEmpty());
            assertCourseViewsAreRestricted(connection);
            for (String table : ALLOWED) {
                try (var statement = connection.createStatement()) {
                    statement.setQueryTimeout(10);
                    try (var rs = statement.executeQuery("SELECT 1 FROM MONITOR_IA_V2." + table + " WHERE 1 = 0")) {
                        assertFalse(rs.next());
                    }
                }
            }
        }
    }

    @Test void courseReadReturnsEmptyListOnEmptyDatabaseWithoutInventingAnActor() throws Exception {
        // Diagnostic only: no authorization bypass or additional CourseQueries implementation.
        // Use the explicit list-of-courses shape, bounded to one row, without printing any records.
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (var statement = connection.createStatement()) {
                    statement.execute("SET TRANSACTION READ ONLY");
                }
                var courses = new ArrayList<CourseQueries.Course>();
                try (var statement = connection.prepareStatement("""
                    SELECT ID, CODIGO, NOMBRE, ACTIVO FROM MONITOR_IA_V2.V_CURSOS_LECTURA ORDER BY ID FETCH FIRST 1 ROWS ONLY
                    """)) {
                    statement.setQueryTimeout(10);
                    try (var rs = statement.executeQuery()) {
                        while (rs.next()) courses.add(new CourseQueries.Course(
                            rs.getLong("ID"), rs.getString("CODIGO"), rs.getString("NOMBRE"), rs.getBoolean("ACTIVO")));
                    }
                }
                assertTrue(courses.isEmpty(), "Expected the confirmed empty database; data now exists. Do not delete it to pass this check.");
            } finally { connection.rollback(); }
        }
    }

    @Test void otherCampusTablesAndProtectedSystemTableAreDeniedWithoutReadingRows() throws Exception {
        try (var connection = dataSource.getConnection()) {
            for (String table : DENIED) assertSelectDenied(connection, "MONITOR_IA_V2." + table);
            assertSelectDenied(connection, "SYS.USER$");
        }
    }

    private static Set<String> strings(Connection connection, String sql) throws SQLException {
        var values = new HashSet<String>();
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (var rs = statement.executeQuery(sql)) { while (rs.next()) values.add(rs.getString(1)); }
        }
        return values;
    }

    private static void assertCourseViewsAreRestricted(Connection connection) throws SQLException {
        assertRestrictedView(connection, "V_USUARIOS_CURSOS", List.of("ID", "ROL", "ESTADO"), List.of("PASSWORD_HASH"));
        assertRestrictedView(connection, "V_ESTUDIANTES_CURSOS", List.of("ID", "USUARIO_ID"),
            List.of("CODIGO", "CARRERA", "CICLO", "TELEFONO"));
        assertRestrictedView(connection, "V_PROFESORES_CURSOS", List.of("ID", "USUARIO_ID"),
            List.of("ESPECIALIDAD", "TELEFONO"));
        assertRestrictedView(connection, "V_CURSOS_LECTURA", List.of("ID", "CODIGO", "NOMBRE", "ACTIVO"),
            List.of("DESCRIPCION", "PERIODO", "CREADO_EN"));
        assertRestrictedView(connection, "V_MATRICULAS_CURSOS", List.of("ESTUDIANTE_ID", "CURSO_ID"),
            List.of("ID", "MATRICULADO_POR", "MATRICULADO_EN"));
        assertRestrictedView(connection, "V_ASIGNACIONES_CURSOS", List.of("PROFESOR_ID", "CURSO_ID"),
            List.of("ID", "ASIGNADO_POR", "ASIGNADO_EN"));
    }

    private static void assertRestrictedView(Connection connection, String view,
        List<String> expectedColumns, List<String> forbiddenColumns) throws SQLException {
        // Names come only from fixed constants above, never a request or environment value.
        try (var statement = connection.prepareStatement("""
            SELECT COLUMN_NAME FROM ALL_TAB_COLUMNS
            WHERE OWNER = 'MONITOR_IA_V2' AND TABLE_NAME = ? ORDER BY COLUMN_ID
            """)) {
            statement.setQueryTimeout(10);
            statement.setString(1, view);
            try (var rs = statement.executeQuery()) {
                var columns = new ArrayList<String>();
                while (rs.next()) columns.add(rs.getString(1));
                assertEquals(expectedColumns, columns, view);
            }
        }
        try (var statement = connection.prepareStatement("""
            SELECT v.READ_ONLY, o.STATUS FROM ALL_VIEWS v JOIN ALL_OBJECTS o
              ON o.OWNER = v.OWNER AND o.OBJECT_NAME = v.VIEW_NAME AND o.OBJECT_TYPE = 'VIEW'
            WHERE v.OWNER = 'MONITOR_IA_V2' AND v.VIEW_NAME = ?
            """)) {
            statement.setQueryTimeout(10);
            statement.setString(1, view);
            try (var rs = statement.executeQuery()) {
                assertTrue(rs.next(), "The restricted view must exist and be accessible");
                assertEquals("Y", rs.getString(1));
                assertEquals("VALID", rs.getString(2));
                assertFalse(rs.next());
            }
        }
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            for (String column : forbiddenColumns) {
                var error = assertThrows(SQLException.class, () -> {
                    try (var rs = statement.executeQuery("SELECT " + column + " FROM MONITOR_IA_V2." + view + " WHERE 1 = 0")) {
                        assertFalse(rs.next());
                    }
                });
                assertEquals(904, error.getErrorCode(), "Column must not exist in " + view + " (ORA-00904)");
            }
        }
    }

    private static void assertSelectDenied(Connection connection, String table) throws SQLException {
        // Identifiers come only from fixed test constants, never environment variables or requests.
        try (var statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            var error = assertThrows(SQLException.class, () -> {
                try (var rs = statement.executeQuery("SELECT 1 FROM " + table + " WHERE 1 = 0")) {
                    assertFalse(rs.next());
                }
            }, "Unexpected SELECT access to " + table);
            assertTrue(error.getErrorCode() == 942 || error.getErrorCode() == 1031,
                "Expected ORA-00942/01031 for " + table + ", received code " + error.getErrorCode());
        }
    }
}
