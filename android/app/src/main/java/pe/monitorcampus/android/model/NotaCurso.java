package pe.monitorcampus.android.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

public final class NotaCurso implements Serializable {
    private final String cursoId;
    private final String cursoNombre;
    private final double promedioActual;
    private final String estado; // APROBADO, EN_CURSO, DESAPROBADO
    private final List<EvaluacionItem> evaluaciones;

    public NotaCurso(String cursoId, String cursoNombre, double promedioActual, String estado, List<EvaluacionItem> evaluaciones) {
        this.cursoId = cursoId;
        this.cursoNombre = cursoNombre;
        this.promedioActual = promedioActual;
        this.estado = estado;
        this.evaluaciones = evaluaciones != null ? Collections.unmodifiableList(evaluaciones) : Collections.emptyList();
    }

    public String getCursoId() { return cursoId; }
    public String getCursoNombre() { return cursoNombre; }
    public double getPromedioActual() { return promedioActual; }
    public String getEstado() { return estado; }
    public List<EvaluacionItem> getEvaluaciones() { return evaluaciones; }

    @Override
    public String toString() {
        return "NotaCurso[curso=" + cursoNombre + ", promedio=" + promedioActual + "]";
    }
}
