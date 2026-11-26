package pe.monitorcampus.client;

/** Platform-independent HTTP seam; test servers must never be registered as production authentication. */
@FunctionalInterface
public interface AcademicTransport {
    Response exchange(String method, String relativePath, String bearer, String jsonBody);
    record Response(int status, String body, String retryAfter,boolean demo) {
        public Response(int status,String body,String retryAfter){this(status,body,retryAfter,false);}
        @Override public String toString() { return "AcademicResponse[status=" + status + ",redacted]"; }
    }
}
