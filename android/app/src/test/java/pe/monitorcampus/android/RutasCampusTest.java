package pe.monitorcampus.android;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.data.MockCampusDataSource;
import pe.monitorcampus.android.model.InfoRutaCampus;
import pe.monitorcampus.android.model.RutaOpcion;

public class RutasCampusTest {

    private CampusRepository repository;

    @Before
    public void setUp() {
        repository = CampusRepository.getInstance();
        repository.setDataSource(new MockCampusDataSource());
        repository.setForzarModoDemo(true);
    }

    @Test
    public void testObtenerRutasCampusDestinoValido() throws Exception {
        InfoRutaCampus info = repository.getRutasCampus("token", "Estación Central");
        assertNotNull("La información de ruta no debe ser nula", info);
        assertEquals("SENATI - Sede Independencia (San Martín de Porres)", info.getDestinoSede());
        assertNotNull(info.getEdificioAula());
        assertEquals("08:00 AM", info.getHoraClaseInicio());
        assertFalse("Debe incluir al menos una opción de transporte", info.getOpcionesTransporte().isEmpty());
    }

    @Test
    public void testModosDeTransporteSoportados() throws Exception {
        InfoRutaCampus info = repository.getRutasCampus("token", null);
        boolean tienePublico = false;
        boolean tieneAuto = false;
        boolean tienePie = false;

        for (RutaOpcion op : info.getOpcionesTransporte()) {
            if ("TRANSPORTE_PUBLICO".equals(op.getModoTransporte())) tienePublico = true;
            if ("AUTO_TAXI".equals(op.getModoTransporte())) tieneAuto = true;
            if ("A_PIE".equals(op.getModoTransporte())) tienePie = true;
            assertTrue("La duración debe ser positiva", op.getDuracionMinutos() > 0);
            assertNotNull("Debe indicar línea o acceso", op.getLineaSugerida());
        }

        assertTrue("Debe incluir Transporte Público", tienePublico);
        assertTrue("Debe incluir Auto/Taxi", tieneAuto);
        assertTrue("Debe incluir A Pie / Bici", tienePie);
    }

    @Test
    public void testCalculoAlertaLlegadaTemprano() throws Exception {
        InfoRutaCampus info = repository.getRutasCampus("token", null);
        // Si sale a las 07:00 AM (420 min) y el viaje dura 30 min -> llega a las 07:30 (Margen 30 min para clase a las 08:00)
        String alerta = info.calcularAlertaLlegada(30, 7, 0);
        assertTrue("Debe indicar que llega a tiempo", alerta.contains("Llegarás a tiempo"));
    }

    @Test
    public void testCalculoAlertaLlegadaRiesgoTardanza() throws Exception {
        InfoRutaCampus info = repository.getRutasCampus("token", null);
        // Si sale a las 07:45 AM y el viaje dura 35 min -> llega a las 08:20 (20 min tarde)
        String alerta = info.calcularAlertaLlegada(35, 7, 45);
        assertTrue("Debe emitir aviso orientativo de posible tardanza", alerta.contains("AVISO ORIENTATIVO"));
        assertTrue("Debe calcular los minutos de retraso aproximado", alerta.contains("20 min"));
    }
}
