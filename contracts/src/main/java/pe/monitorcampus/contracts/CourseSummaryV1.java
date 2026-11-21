package pe.monitorcampus.contracts;

import java.util.Objects;

/** Additive proposal for the restricted course projection; Java 17 / Android-compatible. */
public final class CourseSummaryV1 {
    private final long id;
    private final String codigo;
    private final String nombre;
    private final boolean activo;

    public CourseSummaryV1(long id, String codigo, String nombre, boolean activo) {
        if (id <= 0) throw new IllegalArgumentException("Course ID must be positive");
        this.id = id;
        this.codigo = Objects.requireNonNull(codigo);
        this.nombre = Objects.requireNonNull(nombre);
        this.activo = activo;
    }

    public long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public boolean isActivo() { return activo; }
}
