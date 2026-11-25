package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class EvaluacionItem implements Serializable {
    private final String concepto;
    private final double pesoPorcentaje;
    private final double nota;
    private final String fecha;

    public EvaluacionItem(String concepto, double pesoPorcentaje, double nota, String fecha) {
        this.concepto = concepto;
        this.pesoPorcentaje = pesoPorcentaje;
        this.nota = nota;
        this.fecha = fecha;
    }

    public String getConcepto() { return concepto; }
    public double getPesoPorcentaje() { return pesoPorcentaje; }
    public double getNota() { return nota; }
    public String getFecha() { return fecha; }

    @Override
    public String toString() {
        return "EvaluacionItem[" + concepto + ": " + nota + " (" + pesoPorcentaje + "%)]";
    }
}
