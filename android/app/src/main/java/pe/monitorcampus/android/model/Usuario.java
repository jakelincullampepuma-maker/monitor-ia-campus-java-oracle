package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class Usuario implements Serializable {
    private final String id;
    private final String identificador;
    private final String nombreCompleto;
    private final String rol;
    private final String token;
    private final boolean modoDemo;
    private final boolean backendPruebas;

    public Usuario(String id, String identificador, String nombreCompleto, String rol, String token, boolean modoDemo) {
        this(id,identificador,nombreCompleto,rol,token,modoDemo,false);
    }
    public Usuario(String id,String identificador,String nombreCompleto,String rol,String token,boolean modoDemo,boolean backendPruebas){
        this.id = id;
        this.identificador = identificador;
        this.nombreCompleto = nombreCompleto;
        this.rol = rol;
        this.token = token;
        this.modoDemo = modoDemo;
        this.backendPruebas=backendPruebas;
    }

    public String getId() { return id; }
    public String getIdentificador() { return identificador; }
    public String getNombreCompleto() { return nombreCompleto; }
    public String getRol() { return rol; }
    public String getToken() { return token; }
    public boolean isModoDemo() { return modoDemo; }
    public boolean isBackendPruebas(){return backendPruebas;}

    @Override
    public String toString() {
        return "Usuario[redacted,modoDemo=" + modoDemo + ",backendPruebas="+backendPruebas+"]";
    }
}
