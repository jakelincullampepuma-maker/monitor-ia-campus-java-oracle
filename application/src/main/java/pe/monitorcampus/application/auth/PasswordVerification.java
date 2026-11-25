package pe.monitorcampus.application.auth;

/** Trusted hashing adapter; never retain, log or transform the supplied characters. */
@FunctionalInterface
public interface PasswordVerification {
    boolean matches(CharSequence password, String encoded);
}
