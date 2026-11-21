package pe.monitorcampus.application;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/** Internal result, not a shared API DTO. Validates even the lookahead row before returning data. */
public record AcademicRecordPage<T>(List<T> items, int limit, Long nextAfterId) {
    public AcademicRecordPage {
        items = List.copyOf(items);
        if (limit < 1 || limit > AcademicRecordPageRequest.MAX_LIMIT || items.size() > limit
            || (nextAfterId != null && (nextAfterId <= 0 || items.size() != limit)))
            throw new IllegalArgumentException("Invalid record page result");
    }

    public boolean hasNext() { return nextAfterId != null; }

    static <T> AcademicRecordPage<T> from(List<T> rows, AcademicRecordPageRequest page,
                                         ToLongFunction<T> id, Predicate<T> inScope) {
        var safeRows = List.copyOf(rows);
        if (safeRows.size() > page.fetchLimit()) throw new IllegalStateException("Record repository exceeded page limit");
        long previous = page.afterId();
        for (T row : safeRows) {
            long current = id.applyAsLong(row);
            if (current <= previous || !inScope.test(row)) throw new IllegalStateException("Record repository violated scope or order");
            previous = current;
        }
        boolean more = safeRows.size() > page.limit();
        var items = safeRows.subList(0, Math.min(safeRows.size(), page.limit()));
        return new AcademicRecordPage<>(items, page.limit(), more ? id.applyAsLong(items.getLast()) : null);
    }
}
