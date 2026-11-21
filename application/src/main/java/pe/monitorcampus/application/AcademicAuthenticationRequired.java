package pe.monitorcampus.application;

/** No verified academic identity was supplied by the trusted server boundary. */
public class AcademicAuthenticationRequired extends RuntimeException {
    public AcademicAuthenticationRequired() { super("An authenticated academic identity is required"); }
}
