package pe.monitorcampus.contracts;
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
