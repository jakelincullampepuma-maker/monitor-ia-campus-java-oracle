package pe.monitorcampus.oracleadapter;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

/** JDBC doubles only: no server, SQL engine, or claim of Oracle integration. */
class JdbcCourseQueriesTest {
    @Test void bindsServerIdentityAndMapsOracleBooleanWithoutSelectingSecurityFields() {
        var fixture = new JdbcDouble();
        var courses = new JdbcCourseQueries(fixture.dataSource()).visibleTo(907);
        assertEquals(1, courses.size());
        assertEquals(31, courses.getFirst().id());
        assertEquals("JAVA-21", courses.getFirst().codigo());
        assertEquals("Programación", courses.getFirst().nombre());
        assertTrue(courses.getFirst().activo());
        assertEquals(List.of(907L), fixture.parameters);
        assertFalse(fixture.sql.contains("907"));
        assertTrue(fixture.sql.contains("u.ID = ?"));
        assertTrue(fixture.resultClosed && fixture.statementClosed && fixture.connectionClosed);
        assertThrows(UnsupportedOperationException.class, courses::clear);
    }

    @Test void noRowsAndInactiveCourseFlagAreNotInvented() {
        var fixture = new JdbcDouble();
        fixture.hasRow = false;
        assertTrue(new JdbcCourseQueries(fixture.dataSource()).visibleTo(5).isEmpty());
        fixture = new JdbcDouble();
        fixture.active = false;
        assertFalse(new JdbcCourseQueries(fixture.dataSource()).visibleTo(5).getFirst().activo());
    }

    @Test void invalidIdentityDoesNotAcquireConnection() {
        var fixture = new JdbcDouble();
        var queries = new JdbcCourseQueries(fixture.dataSource());
        for (long id : new long[]{0, -1, Long.MIN_VALUE})
            assertThrows(IllegalArgumentException.class, () -> queries.visibleTo(id));
        assertEquals(0, fixture.connections);
    }

    @Test void sqlFailuresPropagateAndReleaseResources() {
        var fixture = new JdbcDouble();
        fixture.failQuery = true;
        assertThrows(org.springframework.dao.DataAccessException.class,
            () -> new JdbcCourseQueries(fixture.dataSource()).visibleTo(4));
        assertTrue(fixture.statementClosed && fixture.connectionClosed);
    }

    @Test void queryUsesSeparateProfilesAndOneDatabaseSideScopeForAllRoles() {
        var fixture = new JdbcDouble();
        new JdbcCourseQueries(fixture.dataSource()).visibleTo(8);
        assertTrue(fixture.sql.contains("m.ESTUDIANTE_ID = e.ID"));
        assertTrue(fixture.sql.contains("e.USUARIO_ID = u.ID AND m.CURSO_ID = c.ID"));
        assertTrue(fixture.sql.contains("a.PROFESOR_ID = p.ID"));
        assertTrue(fixture.sql.contains("p.USUARIO_ID = u.ID AND a.CURSO_ID = c.ID"));
        assertTrue(fixture.sql.contains("u.ESTADO = 'activo'"));
        for (String role : List.of("admin", "profesor", "estudiante"))
            assertTrue(fixture.sql.contains("u.ROL = '" + role + "'"));
        assertFalse(fixture.sql.toLowerCase().contains("password_hash"));
        assertFalse(fixture.sql.contains("SELECT *"));
    }

    @Test void courseLookupRequiresOnlySixRestrictedViewsAndNoBaseTableAccess() {
        var fixture = new JdbcDouble();
        new JdbcCourseQueries(fixture.dataSource()).visibleTo(8);
        var objects = Pattern.compile("MONITOR_IA_V2\\.([A-Z_]+)").matcher(fixture.sql)
            .results().map(match -> match.group(1)).collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("V_CURSOS_LECTURA", "V_USUARIOS_CURSOS", "V_ESTUDIANTES_CURSOS", "V_PROFESORES_CURSOS",
            "V_MATRICULAS_CURSOS", "V_ASIGNACIONES_CURSOS"), objects);
        for (String base : List.of("USUARIOS", "ESTUDIANTES", "PROFESORES", "CURSOS", "MATRICULAS", "ASIGNACIONES_PROFESOR"))
            assertFalse(objects.contains(base), "No direct access to " + base);
        assertTrue(fixture.sql.contains("u.ID = ? AND u.ESTADO = 'activo'"));
        assertEquals(List.of(8L), fixture.parameters);
    }

    private static final class JdbcDouble {
        int connections;
        String sql;
        boolean hasRow = true, active = true, failQuery, advanced;
        boolean resultClosed, statementClosed, connectionClosed;
        final List<Long> parameters = new ArrayList<>();

        DataSource dataSource() {
            return proxy(DataSource.class, (method, args) -> {
                if (method.equals("getConnection")) { connections++; return connection(); }
                return null;
            });
        }
        Connection connection() {
            return proxy(Connection.class, (method, args) -> switch (method) {
                case "prepareStatement" -> { sql = (String) args[0]; yield statement(); }
                case "close" -> { connectionClosed = true; yield null; }
                case "isClosed" -> connectionClosed;
                default -> null;
            });
        }
        PreparedStatement statement() {
            return proxy(PreparedStatement.class, (method, args) -> switch (method) {
                case "setObject", "setLong" -> { parameters.add(((Number) args[1]).longValue()); yield null; }
                case "executeQuery" -> {
                    if (failQuery) throw new SQLException("Synthetic failure", "42000", 942);
                    yield resultSet();
                }
                case "close" -> { statementClosed = true; yield null; }
                case "getConnection" -> connection();
                default -> null;
            });
        }
        ResultSet resultSet() {
            return proxy(ResultSet.class, (method, args) -> switch (method) {
                case "next" -> { boolean row = hasRow && !advanced; advanced = true; yield row; }
                case "getLong" -> 31L;
                case "getString" -> args[0].equals("CODIGO") ? "JAVA-21" : "Programación";
                case "getBoolean" -> active;
                case "close" -> { resultClosed = true; yield null; }
                default -> null;
            });
        }
    }

    @FunctionalInterface
    private interface Invocation { Object call(String method, Object[] args) throws Throwable; }

    private static <T> T proxy(Class<T> type, Invocation invocation) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (instance, method, args) -> {
                if (method.getName().equals("toString")) return "JDBC unit double";
                if (method.getName().equals("equals")) return instance == args[0];
                if (method.getName().equals("hashCode")) return System.identityHashCode(instance);
                Object result = invocation.call(method.getName(), args);
                if (result != null || !method.getReturnType().isPrimitive() || method.getReturnType() == void.class) return result;
                if (method.getReturnType() == boolean.class) return false;
                return 0;
            }));
    }
}
