package pe.monitorcampus.backend.security;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.core.JsonToken;
import pe.monitorcampus.application.auth.PasswordInput;

/** Complete proposed input boundary; deliberately NOT a controller/bean or a security-chain registration. */
public final class AcademicLoginHttpHandler {
    public static final int MAX_BODY_BYTES = 4096;
    private final AcademicLoginFacade facade;
    public AcademicLoginHttpHandler(AcademicLoginFacade facade) { this.facade = Objects.requireNonNull(facade); }

    /** The source key must be derived by a trusted server adapter, never bound from client headers or JSON. */
    public ResponseEntity<?> handle(HttpServletRequest request, String trustedSourceKey) {
        byte[] bytes = null; char[] characters = null; char[] password = null;
        try {
            if (!"POST".equals(request.getMethod()) || !request.isSecure() || request.getQueryString()!=null)
                return error(400);
            var types = Collections.list(request.getHeaders("Content-Type"));
            if (types.size()!=1 || request.getHeader("Content-Encoding")!=null) return error(415);
            MediaType type;
            try {
                type = MediaType.parseMediaType(types.getFirst());
                if (!types.getFirst().matches("(?i)[ \\t]*application/json[ \\t]*(;[ \\t]*charset[ \\t]*=[ \\t]*(UTF-8|\"UTF-8\")[ \\t]*)?")
                    || !"application".equals(type.getType()) || !"json".equals(type.getSubtype())
                    || (type.getCharset()!=null && !StandardCharsets.UTF_8.equals(type.getCharset()))) return error(415);
            }
            catch (RuntimeException invalid) { return error(415); }
            var lengths = Collections.list(request.getHeaders("Content-Length"));
            var transfers = Collections.list(request.getHeaders("Transfer-Encoding"));
            if (lengths.size()>1 || transfers.size()>1 || (!lengths.isEmpty() && !transfers.isEmpty())
                || (!transfers.isEmpty() && !"chunked".equalsIgnoreCase(transfers.getFirst()))) return error(400);
            long declared = request.getContentLengthLong();
            if (!lengths.isEmpty()) {
                if (!lengths.getFirst().matches("[0-9]{1,10}")) return error(400);
                declared = Long.parseLong(lengths.getFirst());
            }
            if (declared>MAX_BODY_BYTES) return error(413);
            bytes = request.getInputStream().readNBytes(MAX_BODY_BYTES+1);
            if (bytes.length>MAX_BODY_BYTES) return error(413);
            if (bytes.length==0 || (declared>=0 && declared!=bytes.length)) return error(400);
            characters = SecretJson.utf8(bytes);
            String identifier = null; boolean remember = false;
            try (var parser = SecretJson.factory(MAX_BODY_BYTES,1024,2,16).createParser(tools.jackson.core.ObjectReadContext.empty(),characters)) {
                if (parser.nextToken()!=JsonToken.START_OBJECT) return error(400);
                while (parser.nextToken()!=JsonToken.END_OBJECT) {
                    if (parser.currentToken()!=JsonToken.PROPERTY_NAME) return error(400);
                    String name = parser.currentName();
                    if (!java.util.Set.of("identificador","password","recordarme").contains(name)) return error(400);
                    var value = parser.nextToken();
                    switch (name) {
                        case "identificador" -> { if (value!=JsonToken.VALUE_STRING) return error(400); identifier=parser.getString(); }
                        case "password" -> {
                            if (value!=JsonToken.VALUE_STRING || parser.getStringLength()>PasswordInput.MAX_UTF8_BYTES) return error(400);
                            password=Arrays.copyOfRange(parser.getStringCharacters(),parser.getStringOffset(),
                                parser.getStringOffset()+parser.getStringLength());
                        }
                        case "recordarme" -> { if (value!=JsonToken.VALUE_FALSE) return error(400); }
                        default -> { return error(400); }
                    }
                }
                if (parser.nextToken()!=null || identifier==null || password==null) return error(400);
            }
            return facade.execute(identifier,password,remember,trustedSourceKey);
        } catch (Exception invalid) { return error(400); }
        finally {
            if (password!=null) Arrays.fill(password,'\0');
            if (characters!=null) Arrays.fill(characters,'\0');
            if (bytes!=null) Arrays.fill(bytes,(byte)0);
        }
    }
    private static ResponseEntity<Map<String,String>> error(int status) {
        String detail = switch(status) {
            case 413 -> "Cuerpo de solicitud demasiado grande.";
            case 415 -> "Se requiere application/json en UTF-8 sin compresion.";
            default -> "Solicitud de autenticacion no valida.";
        };
        return ResponseEntity.status(status).header("Cache-Control","no-store").body(Map.of("detail",detail));
    }
}
