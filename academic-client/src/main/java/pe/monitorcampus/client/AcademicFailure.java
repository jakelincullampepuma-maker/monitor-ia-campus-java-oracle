package pe.monitorcampus.client;

/** Safe public failure. Never includes upstream body, URL, credentials or SQL. */
public final class AcademicFailure extends RuntimeException {
    private final int status;
    private final Integer retryAfterSeconds;
    public AcademicFailure(int status) { this(status, null); }
    public AcademicFailure(int status, Integer retryAfterSeconds) {
        super(message(status)); this.status = status;
        this.retryAfterSeconds = retryAfterSeconds;
    }
    public int status() { return status; }
    public Integer retryAfterSeconds() { return retryAfterSeconds; }
    private static String message(int status) {
        return switch (status) {
            case 400 -> "Solicitud academica no valida.";
            case 401 -> "Autenticacion requerida o sesion vencida.";
            case 403 -> "Acceso academico denegado.";
            case 413 -> "Solicitud demasiado grande.";
            case 415 -> "Se requiere JSON UTF-8.";
            case 429 -> "Limite de intentos alcanzado. Espera antes de volver a intentar.";
            case 502 -> "Respuesta academica no valida.";
            default -> "Servicio academico temporalmente no disponible.";
        };
    }
}
