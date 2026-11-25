package pe.monitorcampus.backend.security;

import java.io.IOException;
import java.io.InputStream;

/** Trusted external secret source. Never bound from HTTP. Implementations must protect access to private JWKs. */
@FunctionalInterface
public interface ExternalJwtKeySource {
    InputStream open() throws IOException;
}
