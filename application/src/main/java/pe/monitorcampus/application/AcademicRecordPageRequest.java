package pe.monitorcampus.application;

/** Internal cursor over record ID; no public REST contract is defined for records yet. */
public record AcademicRecordPageRequest(long afterId, int limit) {
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 100;

    public AcademicRecordPageRequest {
        if (afterId < 0 || limit < 1 || limit > MAX_LIMIT) throw new IllegalArgumentException("Invalid record page");
    }

    public int fetchLimit() { return limit + 1; }
}
