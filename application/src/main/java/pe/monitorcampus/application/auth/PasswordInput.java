package pe.monitorcampus.application.auth;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Owned copy, exact Unicode/UTF-8 validation and best-effort cleanup; no immutable password field. */
public final class PasswordInput implements AutoCloseable {
    private final char[] characters;
    private boolean closed;

    private PasswordInput(char[] source) {
        if (source == null || source.length == 0 || source.length > 72) throw new InvalidAcademicLogin();
        characters = source.clone();
        ByteBuffer bytes = null;
        try {
            for (char character : characters) if (character == 0) throw new InvalidAcademicLogin();
            bytes = StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(characters));
            if (bytes.remaining() > 72) throw new InvalidAcademicLogin();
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

    @Override public void close() { Arrays.fill(characters, '\0'); closed = true; }
    @Override public String toString() { return "PasswordInput[redacted]"; }
}
