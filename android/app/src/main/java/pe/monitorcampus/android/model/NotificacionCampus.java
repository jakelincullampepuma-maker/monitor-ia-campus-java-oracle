package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class NotificacionCampus implements Serializable {
    private final String id;
    private final String mensaje;
    private final String tipo; // "IA", "CLASE", "TARDANZA"
    private final String fechaHora;
    private boolean leida;

    public NotificacionCampus(String id, String mensaje, String tipo, String fechaHora, boolean leida) {
        this.id = id;
        this.mensaje = mensaje;
        this.tipo = tipo;
        this.fechaHora = fechaHora;
        this.leida = leida;
    }

    public String getId() { return id; }
    public String getMensaje() { return mensaje; }
    public String getTipo() { return tipo; }
    public String getFechaHora() { return fechaHora; }
    public boolean isLeida() { return leida; }
    public void setLeida(boolean leida) { this.leida = leida; }
}
