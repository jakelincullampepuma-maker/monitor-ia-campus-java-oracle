package pe.monitorcampus.application.auth;

/** Real signer port. No production keys, configuration or bean is supplied. */
@FunctionalInterface
public interface AcademicTokenIssuer {
    Issued issue(long userId, long credentialVersion);

    record Issued(String value, int expiresIn) {
        public Issued {
            if (value == null || value.isBlank() || expiresIn < 1 || expiresIn > 300)
                throw new IllegalArgumentException("Invalid issued access token");
        }
        @Override public String toString() { return "IssuedAcademicToken[redacted]"; }
    }
}
