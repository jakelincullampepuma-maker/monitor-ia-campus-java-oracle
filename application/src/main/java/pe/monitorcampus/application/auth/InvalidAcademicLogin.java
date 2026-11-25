package pe.monitorcampus.application.auth;

/** Fixed client error, with no submitted value or retained parsing cause. */
public final class InvalidAcademicLogin extends IllegalArgumentException {
    public InvalidAcademicLogin() { super("Invalid academic login request"); }
}
