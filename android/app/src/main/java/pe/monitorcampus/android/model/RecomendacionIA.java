package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class RecomendacionIA implements Serializable {
    private final String id;
    private final String titulo;
    private final String cursoRelacionado;
    private final String tipoRecurso; // PDF, VIDEO, ARTICULO, EJERCICIO
    private final String motivoExplicacion; // Explicabilidad obligatoria según el plan ML
    private final double puntuacionScore;

    public RecomendacionIA(String id, String titulo, String cursoRelacionado, String tipoRecurso,
                           String motivoExplicacion, double puntuacionScore) {
        this.id = id;
        this.titulo = titulo;
        this.cursoRelacionado = cursoRelacionado;
        this.tipoRecurso = tipoRecurso;
        this.motivoExplicacion = motivoExplicacion;
        this.puntuacionScore = puntuacionScore;
    }

    public String getId() { return id; }
    public String getTitulo() { return titulo; }
    public String getCursoRelacionado() { return cursoRelacionado; }
    public String getTipoRecurso() { return tipoRecurso; }
    public String getMotivoExplicacion() { return motivoExplicacion; }
    public double getPuntuacionScore() { return puntuacionScore; }

    @Override
    public String toString() {
        return "RecomendacionIA[titulo=" + titulo + ", motivo=" + motivoExplicacion + "]";
    }
}
