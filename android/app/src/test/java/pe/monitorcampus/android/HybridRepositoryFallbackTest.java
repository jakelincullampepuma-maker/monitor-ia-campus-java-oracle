package pe.monitorcampus.android;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

import java.io.IOException;
import java.util.List;

import pe.monitorcampus.android.data.CampusDataSource;
import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.AsistenciaResumen;
import pe.monitorcampus.android.model.CarneDigital;
import pe.monitorcampus.android.model.Curso;
import pe.monitorcampus.android.model.NotaCurso;
import pe.monitorcampus.android.model.RecomendacionIA;
import pe.monitorcampus.android.model.Usuario;

public class HybridRepositoryFallbackTest {

    private CampusRepository repository;

    @Before
    public void setUp() {
        repository = new CampusRepository();
    }

    @Test
    public void testSinRemoteDataSourceUsaMockDirectamente() throws Exception {
        repository.setRemoteDataSource(null);
        assertTrue(repository.isModoDemoActivo());

        List<Curso> cursos = repository.getCursos("cualquier-token");
        assertNotNull(cursos);
        assertEquals(3, cursos.size());
        assertTrue("Debe registrar que el llamado fue fallback/demo", repository.isUltimoLlamadoFueFallback());
    }

    @Test
    public void testForzarModoDemoActivoUsaMock() throws Exception {
        // Configuramos un DataSource remoto simulado que devolvería 0 cursos si se llamara
        repository.setRemoteDataSource(new CampusDataSource() {
            @Override public Usuario autenticar(String i, String p) { return null; }
            @Override public List<Curso> obtenerCursos(String t) { return List.of(); }
            @Override public AsistenciaResumen obtenerAsistencias(String t, String e) { return null; }
            @Override public List<NotaCurso> obtenerNotas(String t, String e) { return List.of(); }
            @Override public List<RecomendacionIA> obtenerRecomendaciones(String t, String e) { return List.of(); }
            @Override public CarneDigital obtenerCarneDigital(String t, String e) { return null; }
            @Override public pe.monitorcampus.android.model.InfoRutaCampus obtenerRutasCampus(String t, String o) { return null; }
            @Override public boolean esModoDemo() { return false; }
        });

        repository.setForzarModoDemo(true);
        assertTrue(repository.isModoDemoActivo());

        List<Curso> cursos = repository.getCursos("mock-token");
        // Debe haber usado el mock (3 cursos) y no el remoto vacío
        assertEquals(3, cursos.size());
        assertTrue(repository.isUltimoLlamadoFueFallback());
    }

    @Test
    public void testFallbackPorFalloDeRedEnRemoteDataSource() throws Exception {
        // Simulamos un DataSource remoto que lanza IOException (simulando timeout o servidor caído)
        repository.setRemoteDataSource(new CampusDataSource() {
            @Override public Usuario autenticar(String i, String p) throws IOException { throw new IOException("Conexión rehusada: 10.0.2.2:8080"); }
            @Override public List<Curso> obtenerCursos(String t) throws IOException { throw new IOException("Timeout 5000ms"); }
            @Override public AsistenciaResumen obtenerAsistencias(String t, String e) throws IOException { throw new IOException("Host inalcanzable"); }
            @Override public List<NotaCurso> obtenerNotas(String t, String e) throws IOException { throw new IOException("Red no disponible"); }
            @Override public List<RecomendacionIA> obtenerRecomendaciones(String t, String e) throws IOException { throw new IOException("Error 503"); }
            @Override public CarneDigital obtenerCarneDigital(String t, String e) throws IOException { throw new IOException("Error"); }
            @Override public pe.monitorcampus.android.model.InfoRutaCampus obtenerRutasCampus(String t, String o) throws IOException { throw new IOException("Ruta caída"); }
            @Override public boolean esModoDemo() { return false; }
        });

        repository.setForzarModoDemo(false);

        // Al consultar cursos, debe capturar el IOException y devolver los 3 cursos del mock de contingencia
        List<Curso> cursos = repository.getCursos("token-test");
        assertNotNull(cursos);
        assertEquals(3, cursos.size());
        assertTrue("Debe marcarse la bandera de fallback", repository.isUltimoLlamadoFueFallback());
        assertTrue("El mensaje debe reflejar que el backend estuvo inaccesible",
                repository.getUltimoMensajeError().contains("Backend inaccesible"));
    }

    @Test(expected = SecurityException.class)
    public void testNoHaceFallbackEnErroresDeSeguridad401o403() throws Exception {
        // En caso de 401/403 (SecurityException), NO debe simular éxito con mocks sino propagar el error a la UI
        repository.setRemoteDataSource(new CampusDataSource() {
            @Override public Usuario autenticar(String i, String p) { throw new SecurityException("401 Unauthorized"); }
            @Override public List<Curso> obtenerCursos(String t) { return List.of(); }
            @Override public AsistenciaResumen obtenerAsistencias(String t, String e) { return null; }
            @Override public List<NotaCurso> obtenerNotas(String t, String e) { return List.of(); }
            @Override public List<RecomendacionIA> obtenerRecomendaciones(String t, String e) { return List.of(); }
            @Override public CarneDigital obtenerCarneDigital(String t, String e) { return null; }
            @Override public pe.monitorcampus.android.model.InfoRutaCampus obtenerRutasCampus(String t, String o) { return null; }
            @Override public boolean esModoDemo() { return false; }
        });

        repository.setForzarModoDemo(false);
        repository.login("user", "pass"); // Debe propagar SecurityException
    }
}
