package pe.monitorcampus.contracts;

import java.util.List;

/** Pagination metadata is separate from the four-field course items. No invented total count. */
public final class MyCoursesPageV1 {
    private final List<CourseSummaryV1> items;
    private final int limit;
    private final Long nextAfterId;

    public MyCoursesPageV1(List<CourseSummaryV1> items, int limit, Long nextAfterId) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("Invalid page limit");
        this.items = List.copyOf(items);
        if (this.items.size() > limit || (nextAfterId != null && (this.items.size() != limit
            || nextAfterId.longValue() != this.items.get(this.items.size() - 1).getId())))
            throw new IllegalArgumentException("Invalid page cursor");
        this.limit = limit;
        this.nextAfterId = nextAfterId;
    }

    public List<CourseSummaryV1> getItems() { return items; }
    public int getLimit() { return limit; }
    public boolean isHasNext() { return nextAfterId != null; }
    public Long getNextAfterId() { return nextAfterId; }
}
