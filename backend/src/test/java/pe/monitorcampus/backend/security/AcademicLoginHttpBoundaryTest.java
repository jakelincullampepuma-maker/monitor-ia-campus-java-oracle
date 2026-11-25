package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;
import tools.jackson.databind.json.JsonMapper;

/** Only the test harness maps the route. No production login controller is added. */
class AcademicLoginHttpBoundaryTest {
    static final char[] PASSWORD = (" " + new String(password()) + "\u00e9 ").toCharArray();
    static final String HASH = hash(PASSWORD);
    final MutableClock clock = new MutableClock();
    final Rs256AcademicTokens tokens = tokens(clock);
    int attempts, credentialReads, passwordChecks;
    boolean unavailable, limited;
    final AcademicLoginHttpHandler handler = new AcademicLoginHttpHandler(new AcademicLoginFacade(new LoginAcademic(
        identifier -> { credentialReads++; if (unavailable) throw new IllegalStateException("PRIVATE_SENTINEL");
            return identifier.equals("offline-academic") ? Optional.of(new AcademicCredentials.Credential(
                new CredentialStateQueries.State(71,1,true,null),HASH)) : Optional.empty(); },
        id -> Optional.of(new CredentialStateQueries.State(71,1,true,null)),
        id -> Optional.of(new CourseAccess.Actor(71,CampusRole.estudiante,true)),
        (password, hash) -> { passwordChecks++; return new BCryptAcademicPasswordVerifier().matches(password, hash); },tokens,
        (id,source) -> { attempts++; return new LoginAttemptGate.Decision(!limited,limited?30:0); },clock,HASH)));
    final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Harness(handler)).build();
    final JsonMapper json = new JsonMapper();

    @AfterAll static void eraseTestInput() { Arrays.fill(PASSWORD,'\0'); }
    @Test void strictHttpsJsonReusesRealLoginPreservesPasswordAndCannotAcceptClientIdentity() throws Exception {
        var response = mvc.perform(request(payload()).header("X-User-Id","999").header("X-Role","admin")).andReturn().getResponse();
        assertEquals(200,response.getStatus()); assertEquals("no-store",response.getHeader("Cache-Control"));
        assertEquals("no-cache",response.getHeader("Pragma"));
        var body = json.readTree(response.getContentAsString()); assertEquals(4,body.size());
        assertEquals("estudiante",body.get("rol").asString());
        assertEquals(71,tokens.verify(body.get("access_token").asString()).userId());
        assertEquals(1,attempts); assertEquals(1,credentialReads);
    }
    @Test void malformedAmbiguousUnexpectedAndIncorrectlyTypedJsonNeverReachesLogin() throws Exception {
        for (String body : List.of("", "null","[]","{}","{\"identificador\":\"abc\"}",
            "{\"password\":\"synthetic\"}", "{\"identificador\":12,\"password\":\"synthetic\"}",
            "{\"identificador\":\"abc\",\"password\":null}", "{\"identificador\":\"abc\",\"password\":{}}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\",\"recordarme\":true}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\",\"recordarme\":\"false\"}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\",\"userId\":71}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\",\"role\":\"profesor\"}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\",\"password\":\"duplicate\"}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\",\"pass\\u0077ord\":\"duplicate\"}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\"} {}",
            "{'identificador':'abc','password':'synthetic'}",
            "{\"identificador\":\"abc\",\"password\":\"synthetic\",}",
            "{/*comment*/\"identificador\":\"abc\",\"password\":\"synthetic\"}")) {
            error(request(body.getBytes(StandardCharsets.UTF_8)),400);
        }
        assertEquals(0,attempts); assertEquals(0,credentialReads);
    }
    @Test void unicodeAndPasswordByteBoundsAreValidatedBeforeAnyCredentialRead() throws Exception {
        for (String identifier : List.of("ab","\uD83D\uDE00".repeat(2),"a".repeat(51))) {
            error(request(json.writeValueAsBytes(Map.of("identificador",identifier,"password","synthetic"))),400);
        }
        for (String password : List.of("", "x".repeat(73), "\u00e9".repeat(37), "\uD83D\uDE00".repeat(19),
            "\u00e9".repeat(36) + "a", "\uD83D\uDE00".repeat(18) + "a", "x\0y")) {
            error(request(json.writeValueAsBytes(Map.of("identificador","offline-academic","password",password))),400);
        }
        error(request("{\"identificador\":\"\\uD800\",\"password\":\"synthetic\"}".getBytes(StandardCharsets.UTF_8)),400);
        error(request("{\"identificador\":\"offline-academic\",\"password\":\"\\uD800\"}".getBytes(StandardCharsets.UTF_8)),400);
        error(request(new byte[]{(byte)0xc3,(byte)0x28}),400);
        error(request("{}".getBytes(StandardCharsets.UTF_16)),400);
        assertEquals(0,attempts); assertEquals(0,credentialReads);
        assertEquals(0,passwordChecks,"Invalid bytes/Unicode must never reach BCrypt");
    }
    @Test void exactly72Utf8BytesReachBcryptThroughHttpForAsciiAccentsAndEmojis() throws Exception {
        for (String value : List.of("a".repeat(72), "\u00e9".repeat(36), "\uD83D\uDE00".repeat(18))) {
            // Deliberately different from the ephemeral fixture password: valid input reaches a real mismatch.
            error(request(json.writeValueAsBytes(Map.of("identificador","offline-academic","password",value))),401);
        }
        assertEquals(3,passwordChecks); assertEquals(3,attempts); assertEquals(3,credentialReads);
    }
    @Test void exactBodyLimitIsAcceptedAndBothDeclaredAndStreamingOversizeAreBounded() throws Exception {
        byte[] valid = payload(); byte[] boundary = Arrays.copyOf(valid,4096);
        Arrays.fill(boundary,valid.length,boundary.length,(byte)' ');
        var accepted = mvc.perform(request(boundary)).andReturn().getResponse(); assertEquals(200,accepted.getStatus());
        error(request(Arrays.copyOf(boundary,4097)),413);
        error(request(valid).header("Content-Length","5000"),413);
        error(request(valid).header("Content-Length","0"),400);
        int[] read = {0};
        var streamRequest = new MockHttpServletRequest("POST","/api/v1/auth/login") {
            @Override public long getContentLengthLong() { return -1; }
            @Override public ServletInputStream getInputStream() {
                return new ServletInputStream() {
                    @Override public int read() { read[0]++; return ' '; }
                    @Override public boolean isFinished() { return false; }
                    @Override public boolean isReady() { return true; }
                    @Override public void setReadListener(ReadListener listener) { }
                };
            }
        };
        streamRequest.setSecure(true); streamRequest.setContentType("application/json");
        assertEquals(413,handler.handle(streamRequest,"offline-source-opaque").getStatusCode().value());
        assertEquals(4097,read[0],"Unknown-length streams must be bounded before deserialization");
        assertEquals(1,attempts); assertEquals(1,credentialReads);
    }
    @Test void queryForwardedTlsMediaCompressionAndFramingCannotBypassTheBoundary() throws Exception {
        byte[] valid = payload();
        error(request(valid).queryParam("userId","71"),400);
        error(request(valid).queryParam("unexpected",""),400);
        error(request(valid).secure(false).header("X-Forwarded-Proto","https"),400);
        for (String media : List.of("text/plain","application/problem+json","application/json;charset=UTF-16",
            "application/json;charset=invalid","application/json;ignored=true",
            "application/json;charset=UTF-8;charset=UTF-16"))
            error(request(valid).contentType(media),415);
        error(request(valid).header("Content-Encoding","gzip"),415);
        error(request(valid).header("Content-Length","1").header("Transfer-Encoding","chunked"),400);
        error(request(valid).header("Content-Type","text/plain"),415);
        error(request(valid).header("Content-Length","1","2"),400);
        assertEquals(0,attempts); assertEquals(0,credentialReads);
    }
    @Test void requestValidationAndDependencyOrThrottleErrorsKeepSanitizedResponseContracts() throws Exception {
        unavailable = true; error(request(payload()),503);
        limited = true; var response = mvc.perform(request(payload())).andReturn().getResponse();
        assertEquals(429,response.getStatus()); assertEquals("30",response.getHeader("Retry-After"));
        limited = false; unavailable = false;
        error(request(json.writeValueAsBytes(Map.of("identificador","unknown-offline","password",new String(PASSWORD)))),401);
    }
    byte[] payload() { return json.writeValueAsBytes(Map.of("identificador","offline-academic","password",new String(PASSWORD),"recordarme",false)); }
    MockHttpServletRequestBuilder request(byte[] body) { return post("/api/v1/auth/login").secure(true).contentType("application/json;charset=UTF-8").content(body); }
    void error(MockHttpServletRequestBuilder request, int status) throws Exception {
        var response = mvc.perform(request).andReturn().getResponse(); assertEquals(status,response.getStatus());
        var body = json.readTree(response.getContentAsString()); assertEquals(1,body.size()); assertTrue(body.has("detail"));
        assertFalse(body.toString().contains("PRIVATE_SENTINEL")); assertFalse(body.toString().contains("Exception"));
    }
    @RestController static final class Harness {
        final AcademicLoginHttpHandler handler;
        Harness(AcademicLoginHttpHandler handler) { this.handler=handler; }
        @PostMapping("/api/v1/auth/login") ResponseEntity<?> login(HttpServletRequest request) {
            return handler.handle(request,"offline-source-opaque");
        }
    }
}
