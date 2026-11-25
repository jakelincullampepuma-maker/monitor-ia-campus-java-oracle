package pe.monitorcampus.contracts;
/**
 * Transport DTO, not an authentication or validation boundary. Password input is limited to
 * 1..72 UTF-8 bytes by the schema policy and server, without trimming or normalization.
 * JSON maxLength counts Unicode code points; consumers still need a UTF-8 byte check.
 */
public final class LoginRequest {
    private final String identificador;
    private final String password;
    private final boolean recordarme;
    public LoginRequest(String identificador, String password, boolean recordarme) {
        this.identificador = identificador; this.password = password; this.recordarme = recordarme;
    }
    public String getIdentificador() { return identificador; }
    public String getPassword() { return password; }
    public boolean isRecordarme() { return recordarme; }
    @Override public String toString() { return "LoginRequest[credentials=REDACTED]"; }
}
