package pe.monitorcampus.client;

import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;

/** Client validation complements, and never replaces, the I1 server boundary. No transformations. */
public final class AcademicInput {
    private AcademicInput() {}
    public static void login(String identifier, String password) {
        if (identifier == null || password == null || identifier.codePointCount(0, identifier.length()) < 3
            || identifier.codePointCount(0, identifier.length()) > 50
            || identifier.codePoints().anyMatch(c -> Character.isISOControl(c) || c >= 0xD800 && c <= 0xDFFF))
            throw new AcademicFailure(400);
        try {
            if (password.indexOf('\0') >= 0) throw new AcademicFailure(400);
            var bytes = StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(password));
            try { if (bytes.remaining() < 1 || bytes.remaining() > 72) throw new AcademicFailure(400); }
            finally { if (bytes.hasArray()) java.util.Arrays.fill(bytes.array(), (byte) 0); }
        } catch (java.nio.charset.CharacterCodingException invalid) { throw new AcademicFailure(400); }
    }
}
