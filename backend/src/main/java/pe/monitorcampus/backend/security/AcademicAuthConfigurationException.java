package pe.monitorcampus.backend.security;

/** No paths, material, provider messages or causes are retained. */
public final class AcademicAuthConfigurationException extends RuntimeException {
    public AcademicAuthConfigurationException() { super("Academic authentication configuration unavailable or invalid"); }
}
