package pe.monitorcampus.backend.security;

import java.util.regex.Pattern;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pe.monitorcampus.application.auth.PasswordVerification;
import pe.monitorcampus.application.auth.PasswordInput;
import pe.monitorcampus.application.auth.InvalidAcademicLogin;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;

/** Actual Spring BCrypt, raw 2b format. Not a bean; validates before every native BCrypt operation. */
public final class BCryptAcademicPasswordVerifier implements PasswordVerification {
    private static final Pattern HASH = Pattern.compile("\\$2b\\$(12|13|14)\\$[./A-Za-z0-9]{53}");
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(BCryptPasswordEncoder.BCryptVersion.$2B, 12);

    @Override public boolean matches(CharSequence password, String encoded) {
        if (encoded == null || !HASH.matcher(encoded).matches()) throw new AcademicIdentityUnavailable();
        if (password == null || password.length() == 0 || password.length() > PasswordInput.MAX_UTF8_BYTES)
            throw new InvalidAcademicLogin();
        char[] characters = new char[password.length()];
        try {
            for (int i = 0; i < characters.length; i++) characters[i] = password.charAt(i);
            try (var input = PasswordInput.copyOf(characters)) { return input.matches(encoder::matches, encoded); }
        }
        catch (InvalidAcademicLogin rejected) { throw rejected; }
        catch (RuntimeException failure) { throw new AcademicIdentityUnavailable(); }
        finally { java.util.Arrays.fill(characters, '\0'); }
    }

    /** Hash calculation for future approved provisioning. No registration, password change, bean or storage. */
    public String encode(char[] password) {
        try (var input = PasswordInput.copyOf(password)) { return input.encode(encoder::encode); }
        catch (InvalidAcademicLogin rejected) { throw rejected; }
        catch (RuntimeException failure) { throw new AcademicIdentityUnavailable(); }
    }
}
