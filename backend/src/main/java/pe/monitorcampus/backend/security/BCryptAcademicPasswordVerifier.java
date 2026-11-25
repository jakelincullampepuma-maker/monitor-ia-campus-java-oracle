package pe.monitorcampus.backend.security;

import java.util.regex.Pattern;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pe.monitorcampus.application.auth.PasswordVerification;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;

/** Actual Spring BCrypt, raw 2b format. Not a bean; input bytes are bounded by PasswordInput. */
public final class BCryptAcademicPasswordVerifier implements PasswordVerification {
    private static final Pattern HASH = Pattern.compile("\\$2b\\$(12|13|14)\\$[./A-Za-z0-9]{53}");
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(BCryptPasswordEncoder.BCryptVersion.$2B, 12);

    @Override public boolean matches(CharSequence password, String encoded) {
        if (encoded == null || !HASH.matcher(encoded).matches()) throw new AcademicIdentityUnavailable();
        try { return encoder.matches(password, encoded); }
        catch (RuntimeException failure) { throw new AcademicIdentityUnavailable(); }
    }
}
