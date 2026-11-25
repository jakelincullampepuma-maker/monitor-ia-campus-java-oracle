package pe.monitorcampus.backend.security;

import java.util.Map;
import java.util.Objects;
import org.springframework.http.ResponseEntity;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.auth.InvalidAcademicLogin;
import pe.monitorcampus.application.auth.LoginAcademic;
import pe.monitorcampus.application.auth.LoginThrottled;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;

/** Proposed HTTP representation only. No controller, route, bean or request identity binding. */
public final class AcademicLoginFacade {
    private final LoginAcademic login;
    public AcademicLoginFacade(LoginAcademic login) { this.login = Objects.requireNonNull(login); }

    /** Caller owns and clears the supplied characters. The trusted source key is server-derived. */
    public ResponseEntity<?> execute(String identifier, char[] password, boolean remember, String trustedSourceKey) {
        try {
            var result = login.execute(identifier, password, remember, trustedSourceKey);
            return ResponseEntity.ok().header("Cache-Control","no-store").header("Pragma","no-cache").body(Map.of(
                "access_token", result.token().value(), "token_type", "bearer",
                "expires_in", result.token().expiresIn(), "rol", result.role().name()));
        } catch (InvalidAcademicLogin invalid) {
            return error(400,"Solicitud de autenticacion no valida.");
        } catch (AcademicAuthenticationRequired rejected) {
            return error(401,"Credenciales no validas.");
        } catch (LoginThrottled limited) {
            return ResponseEntity.status(429).header("Cache-Control","no-store")
                .header("Retry-After",Integer.toString(limited.retryAfterSeconds()))
                .body(Map.of("detail","Autenticacion temporalmente restringida."));
        } catch (AcademicIdentityUnavailable unavailable) {
            return error(503,"Servicio de identidad temporalmente no disponible.");
        } catch (RuntimeException unexpected) {
            return error(500,"No se pudo completar la autenticacion.");
        }
    }
    private static ResponseEntity<Map<String,String>> error(int status, String detail) {
        return ResponseEntity.status(status).header("Cache-Control","no-store").body(Map.of("detail",detail));
    }
}
