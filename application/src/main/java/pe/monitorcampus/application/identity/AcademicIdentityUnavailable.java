package pe.monitorcampus.application.identity;

/** Sanitized dependency failure. Never retain provider exceptions containing credentials or identity data. */
public final class AcademicIdentityUnavailable extends RuntimeException {
    public AcademicIdentityUnavailable() { super("Academic identity verification temporarily unavailable"); }
}
