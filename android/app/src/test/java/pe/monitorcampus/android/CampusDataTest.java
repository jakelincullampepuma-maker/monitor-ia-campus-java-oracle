package pe.monitorcampus.android;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

import com.google.gson.Gson;
import java.util.List;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.data.MockCampusDataSource;
import pe.monitorcampus.android.model.AsistenciaResumen;
import pe.monitorcampus.android.model.CarneDigital;
import pe.monitorcampus.android.model.Curso;
import pe.monitorcampus.android.model.NotaCurso;
import pe.monitorcampus.android.model.RecomendacionIA;
import pe.monitorcampus.android.model.Usuario;

public class CampusDataTest {

    private CampusRepository repository;
    private Gson gson;

    @Before
    public void setUp() {
        repository = CampusRepository.getInstance();
        repository.setDataSource(new MockCampusDataSource());
        repository.setForzarModoDemo(true);
        gson = new Gson();
    }

    @Test
    public void testAutenticacionExitosaModoDemo() throws Exception {
        Usuario usuario = repository.login("estudiante.demo", "campus2026");
        assertNotNull("El usuario autenticado no debe ser nulo", usuario);
        assertEquals("estudiante.demo", usuario.getIdentificador());
        assertEquals("ESTUDIANTE", usuario.getRol());
        assertTrue("Debe estar marcado explícitamente en modo demo", usuario.isModoDemo());
        assertNotNull("Debe poseer token de sesión demo", usuario.getToken());
    }

    @Test(expected = SecurityException.class)
    public void testAutenticacionCredencialesInvalidas() throws Exception {
        repository.login("invalido", "claveErronea");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testAutenticacionCamposVacios() throws Exception {
        repository.login("", "");
    }

    @Test
    public void testObtenerCursos() throws Exception {
        List<Curso> cursos = repository.getCursos("mock-token");
        assertNotNull("La lista de cursos no debe ser nula", cursos);
        assertEquals("Deben existir 3 cursos configurados en la fixture", 3, cursos.size());

        Curso primero = cursos.get(0);
        assertEquals("INF-401", primero.getCodigo());
        assertTrue("Debe tener créditos mayores a 0", primero.getCreditos() > 0);
        assertNotNull("Debe indicar aula de clase", primero.getAula());
        assertNotNull("Debe indicar horario", primero.getHorario());
    }

    @Test
    public void testObtenerAsistenciasCalculoValido() throws Exception {
        AsistenciaResumen resumen = repository.getAsistencias("mock-token", "USR-2026-001");
        assertNotNull("El resumen de asistencia no debe ser nulo", resumen);
        assertTrue("El porcentaje de asistencia debe ser mayor a 0 y <= 100",
                resumen.getPorcentajeAsistencia() > 0 && resumen.getPorcentajeAsistencia() <= 100.0);
        assertEquals(5, resumen.getTotalSesiones());
        assertFalse("Debe incluir el historial de registros", resumen.getRegistros().isEmpty());
    }

    @Test
    public void testObtenerNotas() throws Exception {
        List<NotaCurso> notas = repository.getNotas("mock-token", "USR-2026-001");
        assertNotNull("La lista de notas no debe ser nula", notas);
        assertEquals(3, notas.size());

        for (NotaCurso nc : notas) {
            assertTrue("El promedio debe estar en escala vigesimal [0-20]",
                    nc.getPromedioActual() >= 0.0 && nc.getPromedioActual() <= 20.0);
            assertFalse("Cada curso debe tener evaluaciones desglosadas", nc.getEvaluaciones().isEmpty());
        }
    }

    @Test
    public void testRecomendacionesIAExplicables() throws Exception {
        List<RecomendacionIA> recs = repository.getRecomendaciones("mock-token", "USR-2026-001");
        assertNotNull("La lista de recomendaciones no debe ser nula", recs);
        assertFalse("Debe contener recomendaciones Top-N", recs.isEmpty());

        for (RecomendacionIA rec : recs) {
            assertNotNull("La recomendación debe tener un motivo o justificación explicable", rec.getMotivoExplicacion());
            assertFalse("La justificación explicable no puede estar vacía", rec.getMotivoExplicacion().trim().isEmpty());
            assertTrue("El score debe estar entre 0 y 1", rec.getPuntuacionScore() >= 0.0 && rec.getPuntuacionScore() <= 1.0);
        }
    }

    @Test
    public void testCarneDigitalInstitucional() throws Exception {
        CarneDigital carne = repository.getCarneDigital("mock-token", "USR-2026-001");
        assertNotNull("El carné digital no debe ser nulo", carne);
        assertNotNull("Debe contener código de estudiante", carne.getCodigoEstudiante());
        assertNotNull("Debe contener datos para el código QR", carne.getQrData());
        assertTrue("El QR data debe incluir el prefijo institucional", carne.getQrData().startsWith("CAMPUS_ID:"));
    }

    @Test
    public void testSerializacionGsonContratos() {
        // Validar que los DTOs serializan y deserializan limpiamente con Gson
        Curso curso = new Curso("C1", "INF-100", "Algoritmos", "Profesor", 4, "A", "Aula 10", "Lun 8-10");
        String json = gson.toJson(curso);
        Curso deserializado = gson.fromJson(json, Curso.class);

        assertEquals(curso.getCodigo(), deserializado.getCodigo());
        assertEquals(curso.getNombre(), deserializado.getNombre());
        assertEquals(curso.getDocente(), deserializado.getDocente());
    }
}
