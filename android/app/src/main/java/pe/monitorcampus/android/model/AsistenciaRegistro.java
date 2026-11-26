package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class AsistenciaRegistro implements Serializable {
    private final String sesionId;
    private final String cursoNombre;
    private final String fecha;
    private final String estado; // PRESENTE, TARDANZA, FALTA, JUSTIFICADO
    private final String horaRegistro;

    public AsistenciaRegistro(String sesionId, String cursoNombre, String fecha, String estado, String horaRegistro) {
        this.sesionId = sesionId;
        this.cursoNombre = cursoNombre;
        this.fecha = fecha;
        this.estado = estado;
        this.horaRegistro = horaRegistro;
    }

    public String getSesionId() { return sesionId; }
    public String getCursoNombre() { return cursoNombre; }
    public String getFecha() { return fecha; }
    public String getEstado() { return estado; }
    public String getHoraRegistro() { return horaRegistro; }

    @Override
    public String toString() {
        return "AsistenciaRegistro[fecha=" + fecha + ", estado=" + estado + ", curso=" + cursoNombre + "]";
    }
}
