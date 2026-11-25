package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pe.monitorcampus.application.auth.InvalidAcademicLogin;
import pe.monitorcampus.application.auth.PasswordInput;

/** Real production-configured encoder and review CHECK; memory-only synthetic inputs, no Oracle. */
class BCryptSqlCompatibilityTest {
    final BCryptAcademicPasswordVerifier codec = new BCryptAcademicPasswordVerifier();

    @Test void realEncoderProducesTwoB12With60BytesMatchingTheActualReviewCheck() throws Exception {
        Pattern sqlCheck = sqlCheck();
        for (String value : List.of("a".repeat(72), "\u00e9".repeat(36), "\uD83D\uDE00".repeat(18))) {
            char[] input = value.toCharArray();
            try {
                assertEquals(72,value.getBytes(StandardCharsets.UTF_8).length);
                String encoded = codec.encode(input);
                assertEquals(60,encoded.length(),"Hash length only; never print its contents");
                assertEquals(60,encoded.getBytes(StandardCharsets.US_ASCII).length);
                assertTrue(encoded.startsWith("$2b$12$"),"Production configuration must be version 2B, cost 12");
                assertFalse(encoded.startsWith("{bcrypt}"));
                assertTrue(sqlCheck.matcher(encoded).matches(),"Generated hash must match the proposed SQL CHECK");
                assertTrue(codec.matches(CharBuffer.wrap(input),encoded));
                assertFalse(codec.matches("different-synthetic-input",encoded));
            } finally { Arrays.fill(input,'\0'); }
        }
        // Metadata only: no password, salt, hash or fragment beyond the public format prefix.
        System.out.println("BCrypt evidence: spring-security-crypto=" + BCryptPasswordEncoder.class.getPackage().getImplementationVersion()
            + "; version=$2b$; cost=12; hashBytes=60; reviewCheckMatches=true; UTF8Boundary=72");
    }

    @Test void oversizeAndMalformedPasswordsFailBeforeHashCallbacksAndAtTheAdapterBoundary() {
        char[] valid = AuthTestSupport.password();
        String encoded;
        try { encoded = codec.encode(valid); } finally { Arrays.fill(valid,'\0'); }
        AtomicInteger encodings = new AtomicInteger();
        AtomicInteger verifications = new AtomicInteger();
        for (char[] invalid : List.of("a".repeat(73).toCharArray(), "\u00e9".repeat(37).toCharArray(),
            "\uD83D\uDE00".repeat(19).toCharArray(), ("\u00e9".repeat(36)+"a").toCharArray(),
            ("\uD83D\uDE00".repeat(18)+"a").toCharArray(), new char[0], new char[]{'\uD800'}, new char[]{'x',0,'y'})) {
            try {
                assertThrows(InvalidAcademicLogin.class,() -> {
                    try (var input = PasswordInput.copyOf(invalid)) {
                        input.encode(raw -> { encodings.incrementAndGet(); return "never-reached"; });
                    }
                });
                assertThrows(InvalidAcademicLogin.class,() -> {
                    try (var input = PasswordInput.copyOf(invalid)) {
                        input.matches((raw,hash) -> { verifications.incrementAndGet(); return true; },encoded);
                    }
                });
                assertThrows(InvalidAcademicLogin.class,() -> codec.encode(invalid));
                assertThrows(InvalidAcademicLogin.class,() -> codec.matches(CharBuffer.wrap(invalid),encoded));
            } finally { Arrays.fill(invalid,'\0'); }
        }
        assertEquals(0,encodings.get()); assertEquals(0,verifications.get());
    }

    @Test void freshSaltsAndExactUnicodeAndSpacesDoNotNormalizeThePassword() {
        char[] password = " synthetic-\u00e9-\uD83D\uDE00 ".toCharArray();
        try {
            String first = codec.encode(password); String second = codec.encode(password);
            assertFalse(first.equals(second),"Independent encodings must use fresh salts");
            assertTrue(codec.matches(CharBuffer.wrap(password),first));
            assertTrue(codec.matches(CharBuffer.wrap(password),second));
            assertFalse(codec.matches("synthetic-\u00e9-\uD83D\uDE00",first),"No trim");
            assertFalse(codec.matches(" synthetic-e\u0301-\uD83D\uDE00 ",first),"No Unicode normalization");
            var closed = PasswordInput.copyOf(password); closed.close();
            assertThrows(IllegalStateException.class,() -> closed.encode(raw -> "never-reached"));
        } finally { Arrays.fill(password,'\0'); }
    }

    private static Pattern sqlCheck() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.isDirectory(root.resolve("database/oracle/proposals"))) root = root.getParent();
        assertNotNull(root,"Review SQL must be available as text");
        String sql = Files.readString(root.resolve("database/oracle/proposals/academic-auth-v1/010_credentials.review.sql"));
        var regex = Pattern.compile("REGEXP_LIKE\\(PASSWORD_BCRYPT, '([^']+)', 'c'\\)").matcher(sql);
        assertTrue(regex.find(),"The BCrypt CHECK must remain explicit");
        return Pattern.compile(regex.group(1));
    }
}
