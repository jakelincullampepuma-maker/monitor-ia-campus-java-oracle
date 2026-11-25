package pe.monitorcampus.backend.security;

/**
 * Internal identity mapped to an existing academic user by a future verified authentication source.
 * Constructing this value does not authenticate anyone. Never bind it from request parameters,
 * headers, roles, or the technical Oracle account.
 */
public record AcademicPrincipal(long userId) {
    public AcademicPrincipal {
        if (userId <= 0) throw new IllegalArgumentException("An academic user ID must be positive");
    }
    @Override public String toString() { return "AcademicPrincipal[redacted]"; }
}
