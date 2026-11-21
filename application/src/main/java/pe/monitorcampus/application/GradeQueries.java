package pe.monitorcampus.application;

import java.math.BigDecimal;
import java.util.List;

/**
 * Future bounded read port, without an Oracle adapter. An eventual query must atomically recheck
 * actor state, ownership/assignment and enrollment while selecting at most page.fetchLimit() rows.
 * Course and student IDs in rows are internal scope checks, not a published response contract.
 */
@FunctionalInterface
public interface GradeQueries {
    List<Grade> readFor(AcademicReadScope scope, AcademicRecordPageRequest page);

    record Grade(long id, long evaluationId, long courseId, long studentUserId, BigDecimal nota) {
        public Grade {
            if (id <= 0 || evaluationId <= 0 || courseId <= 0 || studentUserId <= 0
                || (nota != null && (nota.compareTo(BigDecimal.ZERO) < 0
                    || nota.compareTo(BigDecimal.valueOf(20)) > 0 || nota.scale() > 2)))
                throw new IllegalArgumentException("Invalid internal grade row");
        }
    }
}
