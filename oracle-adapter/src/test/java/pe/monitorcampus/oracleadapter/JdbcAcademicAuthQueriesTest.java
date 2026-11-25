package pe.monitorcampus.oracleadapter;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.*;
import java.time.OffsetDateTime;
import java.util.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.contracts.CampusRole;

/** Capturing JDBC doubles only: no SQL engine, Oracle driver, server or stored credentials. */
class JdbcAcademicAuthQueriesTest {
    @Test void exactIdentifierIsBoundAndLookupUsesOnlyTheTwoProposedViewsWithAnAmbiguityLimit() {
        var db = new Double(); var queries = new JdbcAcademicAuthQueries(db.source());
        assertEquals(0,db.connections);
        var credential = queries.credentials().findByIdentifier("a' OR '1'='1").orElseThrow();
        assertEquals(71,credential.state().userId());
        assertEquals(List.of("a' OR '1'='1"),db.bindings);
        assertFalse(db.sql.contains("a' OR"));
        assertTrue(db.sql.contains("NLSSORT(?, 'NLS_SORT=BINARY')"));
        assertTrue(db.sql.contains("FETCH FIRST 2 ROWS ONLY"));
        assertFalse(db.sql.contains("PASSWORD_HASH"));
        assertEquals(10,db.timeout);
        assertTrue(db.resultClosed && db.statementClosed && db.connectionClosed);
        assertFalse(credential.toString().contains(credential.bcryptHash()));
    }

    @Test void statePreservesDisabledBlockedAndChangedVersionsForLiveJavaChecksWithoutSelectingAHash() {
        var db = new Double(); db.row.put("HABILITADA",BigDecimal.ZERO);
        db.row.put("VERSION_CREDENCIAL",BigDecimal.valueOf(2));
        var until = OffsetDateTime.parse("2026-11-25T10:00:00-05:00"); db.row.put("BLOQUEADA_HASTA",until);
        var state = new JdbcAcademicAuthQueries(db.source()).states().findByUserId(71).orElseThrow();
        assertFalse(state.enabled()); assertEquals(2,state.version()); assertEquals(until.toInstant(),state.blockedUntil());
        assertEquals(List.of(71L),db.bindings); assertFalse(db.sql.contains("PASSWORD"));
        assertFalse(state.usableAt(until.toInstant().minusSeconds(1)));
    }

    @Test void exactAcademicRoleAndStateComeFromTheServerRatherThanTokenOrClientClaims() {
        for (String role : List.of("estudiante","profesor","admin","PROFESOR","unknown")) {
            var db = new Double(); db.row.put("ROL",role); db.row.put("ESTADO","inactivo");
            var actor = new JdbcAcademicAuthQueries(db.source()).actors().findByUserId(71).orElseThrow();
            assertFalse(actor.active());
            assertEquals(List.of(71L),db.bindings); assertFalse(db.sql.contains("PASSWORD"));
            if (role.equals("PROFESOR") || role.equals("unknown")) assertNull(actor.role());
            else assertEquals(CampusRole.valueOf(role),actor.role());
        }
    }

    @Test void missingAndAmbiguousIdentitiesCannotBecomeDefaultAccounts() {
        var db = new Double(); db.rows = 0; var queries = new JdbcAcademicAuthQueries(db.source());
        assertTrue(queries.credentials().findByIdentifier("unknown").isEmpty());
        assertTrue(queries.states().findByUserId(71).isEmpty()); assertTrue(queries.actors().findByUserId(71).isEmpty());
        db.rows = 2;
        sanitized(() -> queries.credentials().findByIdentifier("ambiguous"));
        sanitized(() -> queries.states().findByUserId(71)); sanitized(() -> queries.actors().findByUserId(71));
    }

    @Test void invalidIdsFlagsHashesAndProjectionValuesFailClosedWithoutAValueOrCauseLeak() {
        for (String column : List.of("USUARIO_ID","VERSION_CREDENCIAL")) {
            for (BigDecimal invalid : new BigDecimal[]{null,BigDecimal.ZERO,new BigDecimal("1.5"),new BigDecimal("2147483648")}) {
                var db = new Double(); db.row.put(column,invalid);
                sanitized(() -> new JdbcAcademicAuthQueries(db.source()).states().findByUserId(71));
            }
        }
        for (Object invalid : new Object[]{null,BigDecimal.valueOf(2),new BigDecimal("0.5")}) {
            var db = new Double(); db.row.put("HABILITADA",invalid);
            sanitized(() -> new JdbcAcademicAuthQueries(db.source()).states().findByUserId(71));
        }
        var db = new Double(); db.row.put("PASSWORD_BCRYPT","PRIVATE_SENTINEL");
        sanitized(() -> new JdbcAcademicAuthQueries(db.source()).credentials().findByIdentifier("offline-academic"));
    }

    @Test void invalidArgumentsStopBeforeConnectionAndConnectionOrQueryFailuresReleaseResources() {
        var db = new Double(); var queries = new JdbcAcademicAuthQueries(db.source());
        for (long id : new long[]{0,-1,2147483648L}) {
            assertThrows(IllegalArgumentException.class,() -> queries.states().findByUserId(id));
            assertThrows(IllegalArgumentException.class,() -> queries.actors().findByUserId(id));
        }
        for (String identifier : new String[]{null,"ab","x".repeat(51),"abc\0","\uD800xx"})
            assertThrows(IllegalArgumentException.class,() -> queries.credentials().findByIdentifier(identifier));
        assertEquals(0,db.connections);
        db.failConnection = true; sanitized(() -> queries.states().findByUserId(71));
        db.failConnection = false; db.failQuery = true; sanitized(() -> queries.credentials().findByIdentifier("offline-academic"));
        assertTrue(db.statementClosed && db.connectionClosed);
    }

    private static void sanitized(org.junit.jupiter.api.function.Executable action) {
        var failure = assertThrows(AcademicIdentityUnavailable.class,action);
        assertNull(failure.getCause()); assertFalse(failure.toString().contains("PRIVATE_SENTINEL"));
    }
    static final class Double {
        final Map<String,Object> row = new HashMap<>();
        final List<Object> bindings = new ArrayList<>();
        int connections,rows=1,index,timeout; String sql;
        boolean failConnection,failQuery,resultClosed,statementClosed,connectionClosed;
        Double() {
            for (String column : List.of("ID","USUARIO_ID")) row.put(column,BigDecimal.valueOf(71));
            row.put("HABILITADA",BigDecimal.ONE); row.put("VERSION_CREDENCIAL",BigDecimal.ONE);
            row.put("PASSWORD_BCRYPT","$2b$12$" + ".".repeat(53));
            row.put("ROL","estudiante"); row.put("ESTADO","activo");
        }
        DataSource source() { return proxy(DataSource.class,(name,args) -> {
            if (!name.equals("getConnection")) return null;
            connections++; if (failConnection) throw new SQLException("PRIVATE_SENTINEL","08006");
            index=0; bindings.clear();
            return proxy(Connection.class,(method,values) -> switch (method) {
                case "prepareStatement" -> { sql=(String)values[0]; yield statement(); }
                case "close" -> { connectionClosed=true; yield null; }
                default -> null;
            });
        }); }
        PreparedStatement statement() { return proxy(PreparedStatement.class,(name,args) -> switch (name) {
            case "setObject","setString","setLong" -> { bindings.add(args[1]); yield null; }
            case "setQueryTimeout" -> { timeout=(int)args[0]; yield null; }
            case "executeQuery" -> {
                if (failQuery) throw new SQLException("PRIVATE_SENTINEL","42000",942);
                yield proxy(ResultSet.class,(method,values) -> switch (method) {
                    case "next" -> index++ < rows;
                    case "getString","getBigDecimal","getObject" -> row.get((String)values[0]);
                    case "close" -> { resultClosed=true; yield null; }
                    default -> null;
                });
            }
            case "close" -> { statementClosed=true; yield null; }
            default -> null;
        }); }
    }
    @FunctionalInterface interface Invocation { Object call(String method,Object[] args) throws Throwable; }
    static <T> T proxy(Class<T> type,Invocation operation) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(instance,method,args) -> {
            if (method.getName().equals("toString")) return "Disconnected JDBC double";
            if (method.getName().equals("equals")) return instance==args[0];
            if (method.getName().equals("hashCode")) return System.identityHashCode(instance);
            Object result=operation.call(method.getName(),args);
            if (result!=null || !method.getReturnType().isPrimitive() || method.getReturnType()==void.class) return result;
            return method.getReturnType()==boolean.class ? false : 0;
        }));
    }
}
