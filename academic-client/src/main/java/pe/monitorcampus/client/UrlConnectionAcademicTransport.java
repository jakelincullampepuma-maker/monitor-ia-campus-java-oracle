package pe.monitorcampus.client;

import java.net.URI;
import java.net.HttpURLConnection;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.io.ByteArrayOutputStream;

/** Same transport on JVM and Android. HTTPS defaults; local testing must be explicitly selected. */
public final class UrlConnectionAcademicTransport implements AcademicTransport {
    public enum Mode { HTTPS_REQUIRED, LOCAL_TEST_ONLY }
    private final URI base;
    private final Mode mode;
    public UrlConnectionAcademicTransport(String base) { this(base, Mode.HTTPS_REQUIRED); }
    public UrlConnectionAcademicTransport(String base, Mode mode) {
        try {
            URI value = URI.create(base.endsWith("/") ? base : base + "/");
            boolean local = java.util.Arrays.asList("127.0.0.1", "localhost", "10.0.2.2").contains(value.getHost());
            if (value.getHost() == null || value.getUserInfo() != null || value.getQuery() != null || value.getFragment() != null
                || !"/".equals(value.getPath())
                || !("https".equalsIgnoreCase(value.getScheme()) || mode == Mode.LOCAL_TEST_ONLY && local && "http".equalsIgnoreCase(value.getScheme())))
                throw new IllegalArgumentException();
            this.base = value;
            this.mode = java.util.Objects.requireNonNull(mode);
        } catch (RuntimeException invalid) { throw new IllegalArgumentException("Origen academico no valido"); }
    }
    @Override public Response exchange(String method, String relativePath, String bearer, String body) {
        if (!("GET".equals(method) || "POST".equals(method)) || !relativePath.startsWith("api/v1/")
            || relativePath.contains("..") || relativePath.contains(":") || relativePath.startsWith("/"))
            throw new AcademicFailure(400);
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) base.resolve(relativePath).toURL().openConnection();
            connection.setConnectTimeout(5000); connection.setReadTimeout(5000);
            connection.setInstanceFollowRedirects(false); connection.setRequestMethod(method);
            connection.setRequestProperty("Accept", "application/json");
            if (bearer != null) connection.setRequestProperty("Authorization", "Bearer " + bearer);
            if (body != null) {
                byte[] payload = body.getBytes(StandardCharsets.UTF_8);
                try {
                    if (payload.length > 4096) throw new AcademicFailure(400);
                    connection.setDoOutput(true); connection.setFixedLengthStreamingMode(payload.length);
                    connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    try (var stream = connection.getOutputStream()) { stream.write(payload); }
                } finally { java.util.Arrays.fill(payload, (byte) 0); }
            }
            int status = connection.getResponseCode();
            boolean demo="DEMO".equals(connection.getHeaderField("X-Campus-Test-Source"));
            if(demo && mode!=Mode.LOCAL_TEST_ONLY)throw new AcademicFailure(503);
            if (status != 200) return new Response(status, "", connection.getHeaderField("Retry-After"));
            String contentType = connection.getContentType();
            if (contentType == null || !contentType.toLowerCase(java.util.Locale.ROOT).matches("application/json(?:\\s*;\\s*charset=[\"]?utf-8[\"]?)?"))
                throw new AcademicFailure(502);
            try (var input = connection.getInputStream(); var output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192]; int size;
                while ((size = input.read(buffer)) != -1) {
                    if (output.size() + size > 1_048_576) throw new AcademicFailure(502);
                    output.write(buffer, 0, size);
                }
                String json = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(output.toByteArray())).toString();
                return new Response(status, json, null,demo);
            }
        } catch (AcademicFailure safe) { throw safe; }
        catch (Exception unavailable) { throw new AcademicFailure(503); }
        finally { if (connection != null) connection.disconnect(); }
    }
}
