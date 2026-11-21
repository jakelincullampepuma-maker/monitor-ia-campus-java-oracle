package pe.monitorcampus.application;

/** Keyset pagination; optional activo is a typed Boolean, never a SQL fragment. */
public record CoursePageRequest(long afterId, int limit, Boolean activo) {
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 100;

    public CoursePageRequest {
        if (afterId < 0) throw new IllegalArgumentException("afterId must be non-negative");
        if (limit < 1 || limit > MAX_LIMIT) throw new IllegalArgumentException("limit must be between 1 and 100");
    }

    public int fetchLimit() { return limit + 1; }
}
