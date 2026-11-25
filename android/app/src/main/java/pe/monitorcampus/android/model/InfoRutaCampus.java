package pe.monitorcampus.android.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

public final class InfoRutaCampus implements Serializable {
    private final String destinoSede;
    private final String edificioAula;
    private final String horaClaseInicio; // ej. "08:00"
    private final String origenSeleccionado;
    private final List<RutaOpcion> opcionesTransporte;

    public InfoRutaCampus(String destinoSede, String edificioAula, String horaClaseInicio,
                          String origenSeleccionado, List<RutaOpcion> opcionesTransporte) {
        this.destinoSede = destinoSede;
        this.edificioAula = edificioAula;
        this.horaClaseInicio = horaClaseInicio;
        this.origenSeleccionado = origenSeleccionado;
        this.opcionesTransporte = opcionesTransporte != null ? Collections.unmodifiableList(opcionesTransporte) : Collections.emptyList();
    }

    public String getDestinoSede() { return destinoSede; }
    public String getEdificioAula() { return edificioAula; }
    public String getHoraClaseInicio() { return horaClaseInicio; }
    public String getOrigenSeleccionado() { return origenSeleccionado; }
    public List<RutaOpcion> getOpcionesTransporte() { return opcionesTransporte; }

    /**
     * Calcula la alerta orientativa de llegada:
     * Compara la duración estimada + hora de partida contra la hora de clase.
     * REGLA ANEXO 15: Solo aviso orientativo, NUNCA registrar faltas o sanciones automáticas.
     */
    public String calcularAlertaLlegada(int duracionMinutos, int horaActualHoras, int horaActualMinutos) {
        int tiempoTotalActualMin = (horaActualHoras * 60) + horaActualMinutos;
        int tiempoEstimadoLlegada = tiempoTotalActualMin + duracionMinutos;

        // Asumiendo clase a las 08:00 AM (480 minutos)
        int horaClaseMin = 8 * 60; // 08:00 AM
        int margen = horaClaseMin - tiempoEstimadoLlegada;

        if (margen >= 10) {
            return "✅ Llegarás a tiempo con un margen cómodo de " + margen + " minutos.";
        } else if (margen >= 0) {
            return "⚠️ Tiempo ajustado: Llegarás exactamente a las " + formatearHora(tiempoEstimadoLlegada) + ". Sal de inmediato.";
        } else {
            return "🚨 AVISO ORIENTATIVO: Riesgo de tardanza estimada de " + Math.abs(margen) + " min. Llegada aproximada: " + formatearHora(tiempoEstimadoLlegada) + ".";
        }
    }

    private String formatearHora(int minutosTotales) {
        int h = (minutosTotales / 60) % 24;
        int m = minutosTotales % 60;
        return String.format("%02d:%02d", h, m);
    }
}
