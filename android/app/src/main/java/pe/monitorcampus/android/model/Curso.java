package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class Curso implements Serializable {
    private final String id;
    private final String codigo;
    private final String nombre;
    private final String docente;
    private final int creditos;
    private final String seccion;
    private final String aula;
    private final String horario;

    public Curso(String id, String codigo, String nombre, String docente, int creditos, String seccion, String aula, String horario) {
        this.id = id;
        this.codigo = codigo;
        this.nombre = nombre;
        this.docente = docente;
        this.creditos = creditos;
        this.seccion = seccion;
        this.aula = aula;
        this.horario = horario;
    }

    public String getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getDocente() { return docente; }
    public int getCreditos() { return creditos; }
    public String getSeccion() { return seccion; }
    public String getAula() { return aula; }
    public String getHorario() { return horario; }

    @Override
    public String toString() {
        return "Curso[codigo=" + codigo + ", nombre=" + nombre + ", docente=" + docente + "]";
    }
}
