package pe.monitorcampus.oracleadapter;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import pe.monitorcampus.application.CoursePageRequest;
import pe.monitorcampus.application.MyCourses;
import pe.monitorcampus.domain.CourseAccess;

/** Actual SQL against disposable H2 memory fixtures. Not an Oracle dialect or permission test. */
class MyCoursesSqlTest {
    @Test void studentScopeUsesUserToProfileToEnrollmentWithoutCrossAccess() throws Exception {
        try (var fixture = new Fixture()) {
            assertEquals(List.of(10L, 30L, 40L), fixture.ids(1));
            assertEquals(List.of(20L, 50L), fixture.ids(2));
        }
    }

    @Test void teacherScopeUsesUserToProfileToAssignmentWithoutCrossAccess() throws Exception {
        try (var fixture = new Fixture()) {
            assertEquals(List.of(10L, 30L, 40L), fixture.ids(3));
            assertEquals(List.of(20L, 50L), fixture.ids(4));
        }
    }

    @Test void activeActorWithoutEnrollmentGetsEmptyResults() throws Exception {
        try (var fixture = new Fixture()) {
            var page = fixture.useCase(8).execute(new CoursePageRequest(0, 20, null));
            assertTrue(page.items().isEmpty());
            assertFalse(page.hasNext());
            assertNull(page.nextAfterId());
        }
    }

    @Test void inactivePendingUnknownRoleAdminAndMissingActorsAreDenied() throws Exception {
        try (var fixture = new Fixture()) {
            for (long actor : new long[]{5, 6, 7, 9, 999}) {
                assertThrows(CourseAccess.Denied.class,
                    () -> fixture.useCase(actor).execute(new CoursePageRequest(0, 20, null)));
                assertTrue(fixture.queries.visibleTo(actor, new CoursePageRequest(0, 20, null)).isEmpty());
            }
        }
    }

    @Test void stableKeysetPaginationHasNoDuplicatesOrOtherUsersCourses() throws Exception {
        try (var fixture = new Fixture()) {
            long cursor = 0;
            var ids = new ArrayList<Long>();
            for (int pageNumber = 0; pageNumber < 4; pageNumber++) {
                var page = fixture.useCase(1).execute(new CoursePageRequest(cursor, 1, null));
                assertTrue(page.items().size() <= 1);
                ids.addAll(page.items().stream().map(course -> course.id()).toList());
                if (!page.hasNext()) { assertNull(page.nextAfterId()); break; }
                assertTrue(page.nextAfterId() > cursor);
                cursor = page.nextAfterId();
            }
            assertEquals(List.of(10L, 30L, 40L), ids);
            assertTrue(fixture.useCase(1).execute(new CoursePageRequest(Long.MAX_VALUE, 1, null)).items().isEmpty());
        }
    }

    @Test void booleanFiltersAreAppliedInsideTheSameAuthorizedSqlScope() throws Exception {
        try (var fixture = new Fixture()) {
            assertEquals(List.of(10L, 40L), fixture.useCase(1).execute(new CoursePageRequest(0, 100, true))
                .items().stream().map(course -> course.id()).toList());
            assertEquals(List.of(30L), fixture.useCase(1).execute(new CoursePageRequest(0, 100, false))
                .items().stream().map(course -> course.id()).toList());
            assertTrue(fixture.useCase(2).execute(new CoursePageRequest(0, 100, false)).items().isEmpty());
        }
    }

    @Test void databaseEnforcesTheLookaheadLimitInsteadOfLoadingEveryCourse() throws Exception {
        try (var fixture = new Fixture()) {
            for (int id = 100; id < 230; id++) {
                fixture.sql.update("INSERT INTO MONITOR_IA_V2.CURSOS VALUES (?, ?, ?, TRUE)", id, "OFFLINE", "Offline");
                fixture.sql.update("INSERT INTO MONITOR_IA_V2.MATRICULAS VALUES (101, ?)", id);
            }
            assertEquals(101, fixture.queries.visibleTo(1, new CoursePageRequest(0, 100, null)).size());
            var page = fixture.useCase(1).execute(new CoursePageRequest(0, 100, null));
            assertEquals(100, page.items().size());
            assertTrue(page.hasNext());
        }
    }

    @Test void liveStateAndRoleChecksRemainEffectiveAfterEarlierActorLookup() throws Exception {
        try (var fixture = new Fixture()) {
            assertTrue(fixture.queries.findByUserId(1).orElseThrow().active());
            fixture.sql.update("UPDATE MONITOR_IA_V2.USUARIOS SET ESTADO = 'inactivo' WHERE ID = 1");
            assertTrue(fixture.queries.visibleTo(1, new CoursePageRequest(0, 20, null)).isEmpty());
            fixture.sql.update("UPDATE MONITOR_IA_V2.USUARIOS SET ESTADO = 'activo', ROL = 'admin' WHERE ID = 1");
            assertTrue(fixture.queries.visibleTo(1, new CoursePageRequest(0, 20, null)).isEmpty());
            assertEquals(5, fixture.queries.visibleTo(1).size(), "Legacy admin query is unchanged");
        }
    }

    @Test void positiveUserIdValidationPrecedesAnySql() throws Exception {
        try (var fixture = new Fixture()) {
            assertThrows(IllegalArgumentException.class, () -> fixture.queries.findByUserId(0));
            assertThrows(IllegalArgumentException.class,
                () -> fixture.queries.visibleTo(-1, new CoursePageRequest(0, 20, null)));
        }
    }

    private static final class Fixture implements AutoCloseable {
        final Connection keeper;
        final JdbcTemplate sql;
        final JdbcCourseQueries queries;

        Fixture() throws Exception {
            var dataSource = new JdbcDataSource();
            dataSource.setURL("jdbc:h2:mem:course_unit_" + UUID.randomUUID() + ";MODE=Oracle");
            keeper = dataSource.getConnection();
            sql = new JdbcTemplate(dataSource);
            queries = new JdbcCourseQueries(dataSource);
            sql.execute("CREATE SCHEMA MONITOR_IA_V2");
            sql.execute("CREATE TABLE MONITOR_IA_V2.USUARIOS (ID BIGINT PRIMARY KEY, ROL VARCHAR(30), ESTADO VARCHAR(30))");
            sql.execute("CREATE TABLE MONITOR_IA_V2.ESTUDIANTES (ID BIGINT PRIMARY KEY, USUARIO_ID BIGINT)");
            sql.execute("CREATE TABLE MONITOR_IA_V2.PROFESORES (ID BIGINT PRIMARY KEY, USUARIO_ID BIGINT)");
            sql.execute("CREATE TABLE MONITOR_IA_V2.CURSOS (ID BIGINT PRIMARY KEY, CODIGO VARCHAR(20), NOMBRE VARCHAR(150), ACTIVO BOOLEAN)");
            sql.execute("CREATE TABLE MONITOR_IA_V2.MATRICULAS (ESTUDIANTE_ID BIGINT, CURSO_ID BIGINT)");
            sql.execute("CREATE TABLE MONITOR_IA_V2.ASIGNACIONES_PROFESOR (PROFESOR_ID BIGINT, CURSO_ID BIGINT)");
            sql.execute("CREATE VIEW MONITOR_IA_V2.V_USUARIOS_CURSOS AS SELECT ID, ROL, ESTADO FROM MONITOR_IA_V2.USUARIOS");
            sql.execute("CREATE VIEW MONITOR_IA_V2.V_ESTUDIANTES_CURSOS AS SELECT ID, USUARIO_ID FROM MONITOR_IA_V2.ESTUDIANTES");
            sql.execute("CREATE VIEW MONITOR_IA_V2.V_PROFESORES_CURSOS AS SELECT ID, USUARIO_ID FROM MONITOR_IA_V2.PROFESORES");
            sql.execute("CREATE VIEW MONITOR_IA_V2.V_CURSOS_LECTURA AS SELECT ID, CODIGO, NOMBRE, ACTIVO FROM MONITOR_IA_V2.CURSOS");
            sql.execute("CREATE VIEW MONITOR_IA_V2.V_MATRICULAS_CURSOS AS SELECT ESTUDIANTE_ID, CURSO_ID FROM MONITOR_IA_V2.MATRICULAS");
            sql.execute("CREATE VIEW MONITOR_IA_V2.V_ASIGNACIONES_CURSOS AS SELECT PROFESOR_ID, CURSO_ID FROM MONITOR_IA_V2.ASIGNACIONES_PROFESOR");
            sql.update("INSERT INTO MONITOR_IA_V2.USUARIOS VALUES (1,'estudiante','activo'),(2,'estudiante','activo'),(3,'profesor','activo'),(4,'profesor','activo'),(5,'estudiante','inactivo'),(6,'admin','activo'),(7,'desconocido','activo'),(8,'estudiante','activo'),(9,'estudiante','pendiente')");
            sql.update("INSERT INTO MONITOR_IA_V2.ESTUDIANTES VALUES (101,1),(102,2),(103,5),(108,8),(109,9)");
            sql.update("INSERT INTO MONITOR_IA_V2.PROFESORES VALUES (201,3),(202,4)");
            sql.update("INSERT INTO MONITOR_IA_V2.CURSOS VALUES (10,'OFF-10','Offline 10',TRUE),(20,'OFF-20','Offline 20',TRUE),(30,'OFF-30','Offline 30',FALSE),(40,'OFF-40','Offline 40',TRUE),(50,'OFF-50','Offline 50',TRUE)");
            sql.update("INSERT INTO MONITOR_IA_V2.MATRICULAS VALUES (101,10),(101,30),(101,40),(102,20),(102,50),(103,20),(109,10)");
            sql.update("INSERT INTO MONITOR_IA_V2.ASIGNACIONES_PROFESOR VALUES (201,10),(201,30),(201,40),(202,20),(202,50)");
        }

        MyCourses useCase(long trustedUserId) { return new MyCourses(() -> OptionalLong.of(trustedUserId), queries, queries); }
        List<Long> ids(long trustedUserId) {
            return useCase(trustedUserId).execute(new CoursePageRequest(0, 20, null)).items().stream().map(course -> course.id()).toList();
        }
        public void close() throws Exception { keeper.close(); }
    }
}
