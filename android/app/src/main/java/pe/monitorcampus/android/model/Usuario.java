package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class Usuario implements Serializable {
    private final String id;
    private final String identificador;
    private final String nombreCompleto;
    private final String rol;
    private final String token;
    private final boolean modoDemo;

    public Usuario(String id, String identificador, String nombreCompleto, String rol, String token, boolean modoDemo) {
        this.id = id;
        this.identificador = identificador;
        this.nombreCompleto = nombreCompleto;
        this.rol = rol;
        this.token = token;
        this.modoDemo = modoDemo;
    }

    public String getId() { return id; }
    public String getIdentificador() { return identificador; }
    public String getNombreCompleto() { return nombreCompleto; }
    public String getRol() { return rol; }
    public String getToken() { return token; }
    public boolean isModoDemo() { return modoDemo; }

    @Override
    public String toString() {
        return "Usuario[id=" + id + ", identificador=" + identificador + ", rol=" + rol + ", modoDemo=" + modoDemo + "]";
    }
}
