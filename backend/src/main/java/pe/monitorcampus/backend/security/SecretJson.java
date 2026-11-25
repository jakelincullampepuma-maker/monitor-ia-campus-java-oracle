package pe.monitorcampus.backend.security;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;

/** Local strict readers; never change the application's shared ObjectMapper or retain input in exceptions. */
final class SecretJson {
    private SecretJson() { }
    static JsonFactory factory(int document, int string, int depth, int tokens) {
        return JsonFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .disable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
            .streamReadConstraints(StreamReadConstraints.builder().maxDocumentLength(document)
                .maxStringLength(string).maxNameLength(64).maxNestingDepth(depth).maxTokenCount(tokens).build()).build();
    }
    static char[] utf8(byte[] bytes) throws java.nio.charset.CharacterCodingException {
        CharBuffer decoded = null;
        try {
            decoded = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes));
            char[] result = new char[decoded.remaining()]; decoded.get(result); return result;
        } finally { if (decoded != null && decoded.hasArray()) Arrays.fill(decoded.array(),'\0'); }
    }
}
