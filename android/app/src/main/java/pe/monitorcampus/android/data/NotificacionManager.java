package pe.monitorcampus.android.data;

import java.util.ArrayList;
import java.util.List;
import pe.monitorcampus.android.model.NotificacionCampus;

public final class NotificacionManager {
    private static volatile NotificacionManager instance;
    private final List<NotificacionCampus> notificaciones;

    private NotificacionManager() {
        notificaciones = new ArrayList<>();
        // Notificaciones iniciales no leídas con fecha y hora de envío
        notificaciones.add(new NotificacionCampus("N1", "Nueva recomendación IA disponible para IA y ML", "IA", "Hoy · 07:45 AM", false));
        notificaciones.add(new NotificacionCampus("N2", "Recordatorio: Clase de IA hoy 08:00 AM en Lab 302", "CLASE", "Hoy · 07:30 AM", false));
        notificaciones.add(new NotificacionCampus("N3", "Tienes 1 tardanza registrada en Desarrollo Móvil Java", "TARDANZA", "20 Nov · 02:18 PM", false));
    }

    public static NotificacionManager getInstance() {
        if (instance == null) {
            synchronized (NotificacionManager.class) {
                if (instance == null) {
                    instance = new NotificacionManager();
                }
            }
        }
        return instance;
    }

    public synchronized List<NotificacionCampus> obtenerTodasOrdenadas() {
        List<NotificacionCampus> noLeidas = new ArrayList<>();
        List<NotificacionCampus> leidas = new ArrayList<>();
        for (NotificacionCampus n : notificaciones) {
            if (!n.isLeida()) {
                noLeidas.add(n);
            } else {
                leidas.add(n);
            }
        }
        List<NotificacionCampus> resultado = new ArrayList<>(noLeidas.size() + leidas.size());
        resultado.addAll(noLeidas);
        resultado.addAll(leidas);
        return resultado;
    }

    public synchronized int contarNoLeidas() {
        int count = 0;
        for (NotificacionCampus n : notificaciones) {
            if (!n.isLeida()) count++;
        }
        return count;
    }

    public synchronized void marcarTodasComoLeidas() {
        for (NotificacionCampus n : notificaciones) {
            n.setLeida(true);
        }
    }

    public synchronized void marcarComoLeida(String id) {
        for (NotificacionCampus n : notificaciones) {
            if (n.getId().equals(id)) {
                n.setLeida(true);
                break;
            }
        }
    }

    public synchronized void agregarNotificacion(String id, String mensaje, String tipo, String fechaHora) {
        notificaciones.add(0, new NotificacionCampus(id, mensaje, tipo, fechaHora, false));
    }
}
