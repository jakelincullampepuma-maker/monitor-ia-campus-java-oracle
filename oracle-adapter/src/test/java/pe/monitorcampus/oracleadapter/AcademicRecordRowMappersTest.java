package pe.monitorcampus.oracleadapter;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.List;
import javax.sql.rowset.RowSetMetaDataImpl;
import javax.sql.rowset.RowSetProvider;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import pe.monitorcampus.domain.AttendanceStatus;

/** Disconnected synthetic result rows only: no connection, SQL, driver or database. */
class AcademicRecordRowMappersTest {
    @Test void exactNumericIdsAndNullableGradesPreserveValuesWithoutInventingZeros() throws Exception {
        try (var row = row(false, new BigDecimal("3000000001"), new BigDecimal("18.50"))) {
            var grade = AcademicRecordRowMappers.grades().mapRow(row, 0);
            assertEquals(3000000001L, grade.id());
            assertEquals(71, grade.studentUserId());
            assertEquals(10, grade.courseId());
            assertEquals(new BigDecimal("18.50"), grade.nota());
        }
        try (var row = row(false, BigDecimal.ONE, null)) {
            assertNull(AcademicRecordRowMappers.grades().mapRow(row, 0).nota());
        }
    }

    @Test void nullFractionalNonPositiveOrOverflowingIdsNeverBecomeUsableScopeIds() throws Exception {
        for (String alias : List.of("ID", "EVALUACION_ID", "CURSO_ID", "USUARIO_ID")) {
            for (BigDecimal value : new BigDecimal[]{null, BigDecimal.ZERO, BigDecimal.valueOf(-1),
                new BigDecimal("1.5"), new BigDecimal("9223372036854775808")}) {
                try (var row = row(false, BigDecimal.ONE, null)) {
                    row.updateBigDecimal(alias, value);
                    assertSanitized(() -> AcademicRecordRowMappers.grades().mapRow(row, 0));
                }
            }
        }
        try (var row = row(true, BigDecimal.ONE, "PRESENTE")) {
            row.updateNull("SESION_ID");
            assertSanitized(() -> AcademicRecordRowMappers.attendance().mapRow(row, 0));
        }
    }

    @Test void invalidGradesFailInsteadOfRoundingClampingOrNormalizing() throws Exception {
        for (String value : List.of("-0.01", "20.01", "1.001")) {
            try (var row = row(false, BigDecimal.ONE, new BigDecimal(value))) {
                assertSanitized(() -> AcademicRecordRowMappers.grades().mapRow(row, 0));
            }
        }
    }

    @Test void exactAttendanceStatesRemainDistinctAndUnknownNullOrPaddedStatesFail() throws Exception {
        for (var state : AttendanceStatus.values()) {
            try (var row = row(true, BigDecimal.ONE, state.name())) {
                var attendance = AcademicRecordRowMappers.attendance().mapRow(row, 0);
                assertEquals(state, attendance.estado());
                assertEquals(71, attendance.studentUserId());
            }
        }
        for (String value : new String[]{null, "presente", " PRESENTE", "TARDE ", "PRIVATE_SENTINEL"}) {
            try (var row = row(true, BigDecimal.ONE, value)) {
                assertSanitized(() -> AcademicRecordRowMappers.attendance().mapRow(row, 0));
            }
        }
    }

    @Test void missingProjectionColumnsFailSanitizedRatherThanReadingAnotherIdentifier() throws Exception {
        try (var row = row(true, BigDecimal.ONE, "PRESENTE")) {
            assertSanitized(() -> AcademicRecordRowMappers.grades().mapRow(row, 0));
        }
        try (var row = row(false, BigDecimal.ONE, null)) {
            assertSanitized(() -> AcademicRecordRowMappers.attendance().mapRow(row, 0));
        }
    }

    private static void assertSanitized(org.junit.jupiter.api.function.Executable operation) {
        var failure = assertThrows(DataIntegrityViolationException.class, operation);
        assertEquals("Invalid academic record projection", failure.getMessage());
        assertNull(failure.getCause());
    }

    private static ResultSet row(boolean attendance, BigDecimal id, Object value) throws Exception {
        var rows = RowSetProvider.newFactory().createCachedRowSet();
        var metadata = new RowSetMetaDataImpl();
        metadata.setColumnCount(5);
        String[] columns = {"ID", attendance ? "SESION_ID" : "EVALUACION_ID", "CURSO_ID", "USUARIO_ID",
            attendance ? "ESTADO" : "NOTA"};
        for (int i = 0; i < columns.length; i++) {
            metadata.setColumnName(i + 1, columns[i]);
            metadata.setColumnType(i + 1, attendance && i == 4 ? Types.VARCHAR : Types.NUMERIC);
        }
        rows.setMetaData(metadata);
        rows.moveToInsertRow();
        rows.updateBigDecimal(1, id); rows.updateBigDecimal(2, BigDecimal.valueOf(2));
        rows.updateBigDecimal(3, BigDecimal.TEN); rows.updateBigDecimal(4, BigDecimal.valueOf(71));
        if (value == null) rows.updateNull(5);
        else if (attendance) rows.updateString(5, (String)value);
        else rows.updateBigDecimal(5, (BigDecimal)value);
        rows.insertRow(); rows.moveToCurrentRow(); rows.beforeFirst(); rows.next();
        return rows;
    }
}
