package pe.monitorcampus.application.auth;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Owned copy, exact Unicode/UTF-8 validation and best-effort cleanup; no immutable password field. */
public final class PasswordInput implements AutoCloseable {
    public static final int MAX_UTF8_BYTES = 72;
    private final char[] characters;
    private boolean closed;

    private PasswordInput(char[] source) {
        if (source == null || source.length == 0 || source.length > MAX_UTF8_BYTES) throw new InvalidAcademicLogin();
        characters = source.clone();
        ByteBuffer bytes = null;
        try {
            for (char character : characters) if (character == 0) throw new InvalidAcademicLogin();
            bytes = StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(characters));
            if (bytes.remaining() > MAX_UTF8_BYTES) throw new InvalidAcademicLogin();
        } catch (CharacterCodingException malformed) {
            close();
            throw new InvalidAcademicLogin();
        } catch (RuntimeException invalid) {
            close();
            throw invalid;
        } finally {
            if (bytes != null && bytes.hasArray()) Arrays.fill(bytes.array(), (byte) 0);
        }
    }

    public static PasswordInput copyOf(char[] source) { return new PasswordInput(source); }

    public boolean matches(PasswordVerification verifier, String encoded) {
        if (closed) throw new IllegalStateException("Password input is closed");
        return verifier.matches(CharBuffer.wrap(characters).asReadOnlyBuffer(), encoded);
    }

    /** Trusted encoder only. Reuses the exact same validated input as login; no provisioning or writes. */
    public String encode(java.util.function.Function<CharSequence, String> encoder) {
        if (closed) throw new IllegalStateException("Password input is closed");
        return java.util.Objects.requireNonNull(encoder).apply(CharBuffer.wrap(characters).asReadOnlyBuffer());
    }

    @Override public void close() { Arrays.fill(characters, '\0'); closed = true; }
    @Override public String toString() { return "PasswordInput[redacted]"; }
}
