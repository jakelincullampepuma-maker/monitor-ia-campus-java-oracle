package pe.monitorcampus.oracleadapter;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

/** Parameter/resource/projection checks with disconnected JDBC; SQL semantics still require Oracle testing. */
class JdbcAcademicRecordAccessQueriesTest {
    JdbcAcademicAuthQueriesTest.Double fixture() {
        var db=new JdbcAcademicAuthQueriesTest.Double();
        db.row.put("ACTOR_USER_ID",BigDecimal.valueOf(71)); db.row.put("CURSO_ID",BigDecimal.TEN);
        db.row.put("STUDENT_USER_ID",BigDecimal.valueOf(71)); db.row.put("ACTOR_ASSIGNED",BigDecimal.ZERO);
        return db;
    }
    @Test void scopeIsBoundAndUsesOnlyExistingSixViewsWithEnrollmentAssignmentAndBothActiveStates() {
        var db=fixture(); var queries=new JdbcAcademicRecordAccessQueries(db.source());
        assertEquals(0,db.connections);
        var scope=queries.resolve(71,10,71).orElseThrow();
        assertEquals(71,scope.actorUserId()); assertEquals(10,scope.courseId()); assertTrue(scope.studentEnrolled());
        assertFalse(scope.actorAssignedToCourse()); assertEquals(List.of(71L,10L,71L),db.bindings);
        var names=Pattern.compile("MONITOR_IA_V2\\.([A-Z_]+)").matcher(db.sql).results().map(match -> match.group(1)).collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("V_USUARIOS_CURSOS","V_CURSOS_LECTURA","V_ESTUDIANTES_CURSOS","V_MATRICULAS_CURSOS",
            "V_PROFESORES_CURSOS","V_ASIGNACIONES_CURSOS"),names);
        for (String required:List.of("u.ESTADO = 'activo'","student.ESTADO = 'activo'","student.ROL = 'estudiante'",
            "m.ESTUDIANTE_ID = e.ID AND m.CURSO_ID = c.ID","p.USUARIO_ID = u.ID AND a.CURSO_ID = c.ID",
            "u.ROL = 'estudiante' AND u.ID = student.ID","FETCH FIRST 2 ROWS ONLY")) assertTrue(db.sql.contains(required));
        assertEquals(10,db.timeout); assertTrue(db.resultClosed && db.statementClosed && db.connectionClosed);
    }
    @Test void absentAmbiguousCrossedOrMalformedProjectionNeverBecomesAnAuthorizedScope() {
        var db=fixture(); var queries=new JdbcAcademicRecordAccessQueries(db.source());
        db.rows=0; assertTrue(queries.resolve(71,10,71).isEmpty());
        db.rows=2; assertThrows(DataAccessException.class,() -> queries.resolve(71,10,71)); db.rows=1;
        for (String key:List.of("ACTOR_USER_ID","CURSO_ID","STUDENT_USER_ID","ACTOR_ASSIGNED")) {
            Object original=db.row.get(key);
            for (BigDecimal invalid:new BigDecimal[]{null,new BigDecimal("1.5"),BigDecimal.valueOf(999)}) {
                db.row.put(key,invalid);
                var failure=assertThrows(DataAccessException.class,() -> queries.resolve(71,10,71));
                assertNull(failure.getCause());
            }
            db.row.put(key,original);
        }
    }
    @Test void invalidTargetsStopBeforeConnectingAndDatabaseFailureCannotProduceAnEmptySuccess() {
        var db=fixture(); var queries=new JdbcAcademicRecordAccessQueries(db.source());
        assertThrows(IllegalArgumentException.class,() -> queries.resolve(0,10,71));
        assertThrows(IllegalArgumentException.class,() -> queries.resolve(71,-1,71));
        assertThrows(IllegalArgumentException.class,() -> queries.resolve(71,10,0));
        assertEquals(0,db.connections); db.failQuery=true;
        assertThrows(DataAccessException.class,() -> queries.resolve(71,10,71));
        assertTrue(db.statementClosed && db.connectionClosed);
    }
}
