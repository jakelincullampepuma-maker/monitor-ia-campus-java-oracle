package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class RutaOpcion implements Serializable {
    private final String modoTransporte; // "TRANSPORTE_PUBLICO", "AUTO_TAXI", "A_PIE"
    private final String nombreModo;
    private final int duracionMinutos;
    private final String descripcionRuta;
    private final String lineaSugerida;
    private final String costoEstimado;

    public RutaOpcion(String modoTransporte, String nombreModo, int duracionMinutos,
                      String descripcionRuta, String lineaSugerida, String costoEstimado) {
        this.modoTransporte = modoTransporte;
        this.nombreModo = nombreModo;
        this.duracionMinutos = duracionMinutos;
        this.descripcionRuta = descripcionRuta;
        this.lineaSugerida = lineaSugerida;
        this.costoEstimado = costoEstimado;
    }

    public String getModoTransporte() { return modoTransporte; }
    public String getNombreModo() { return nombreModo; }
    public int getDuracionMinutos() { return duracionMinutos; }
    public String getDescripcionRuta() { return descripcionRuta; }
    public String getLineaSugerida() { return lineaSugerida; }
    public String getCostoEstimado() { return costoEstimado; }

    @Override
    public String toString() {
        return nombreModo + " (" + duracionMinutos + " min) - " + lineaSugerida;
    }
}
