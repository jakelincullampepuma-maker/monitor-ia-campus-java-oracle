package pe.monitorcampus.android.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

public final class AsistenciaResumen implements Serializable {
    private final String estudianteId;
    private final double porcentajeAsistencia;
    private final int totalSesiones;
    private final int totalPresentes;
    private final int totalTardanzas;
    private final int totalFaltas;
    private final List<AsistenciaRegistro> registros;

    public AsistenciaResumen(String estudianteId, double porcentajeAsistencia, int totalSesiones,
                             int totalPresentes, int totalTardanzas, int totalFaltas,
                             List<AsistenciaRegistro> registros) {
        this.estudianteId = estudianteId;
        this.porcentajeAsistencia = porcentajeAsistencia;
        this.totalSesiones = totalSesiones;
        this.totalPresentes = totalPresentes;
        this.totalTardanzas = totalTardanzas;
        this.totalFaltas = totalFaltas;
        this.registros = registros != null ? Collections.unmodifiableList(registros) : Collections.emptyList();
    }

    public String getEstudianteId() { return estudianteId; }
    public double getPorcentajeAsistencia() { return porcentajeAsistencia; }
    public int getTotalSesiones() { return totalSesiones; }
    public int getTotalPresentes() { return totalPresentes; }
    public int getTotalTardanzas() { return totalTardanzas; }
    public int getTotalFaltas() { return totalFaltas; }
    public List<AsistenciaRegistro> getRegistros() { return registros; }

    @Override
    public String toString() {
        return "AsistenciaResumen[%=" + porcentajeAsistencia + ", sesiones=" + totalSesiones + "]";
    }
}
