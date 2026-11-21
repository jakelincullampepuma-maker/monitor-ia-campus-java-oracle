package pe.monitorcampus.application.identity;

/** Exact provider key, supplied by a trusted verifier. Never resolve a link by email or client ID. */
public record ExternalSubject(String issuer, String subject) {
    public ExternalSubject {
        requireOpaqueValue(issuer);
        requireOpaqueValue(subject);
    }

    static void requireOpaqueValue(String value) {
        if (value == null || value.isBlank() || value.length() > 4096
            || value.chars().anyMatch(c -> c < 32 || c == 127))
            throw new IllegalArgumentException("Invalid identity metadata");
    }

    @Override public String toString() { return "ExternalSubject[redacted]"; }
}
