package pe.monitorcampus.android.data;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import pe.monitorcampus.android.model.AsistenciaResumen;
import pe.monitorcampus.android.model.CarneDigital;
import pe.monitorcampus.android.model.Curso;
import pe.monitorcampus.android.model.NotaCurso;
import pe.monitorcampus.android.model.RecomendacionIA;
import pe.monitorcampus.android.model.Usuario;

public class CampusRepository {

    private static volatile CampusRepository instance;

    private final CampusDataSource mockDataSource;
    private CampusDataSource remoteDataSource;

    private boolean forzarModoDemo = false;
    private boolean ultimoLlamadoFueFallback = false;
    private String ultimoMensajeError = "";

    private final ExecutorService ioExecutor;

    public CampusRepository() {
        this.mockDataSource = new MockCampusDataSource();
        this.remoteDataSource = null;
        this.ioExecutor = Executors.newCachedThreadPool();
    }

    public static CampusRepository getInstance() {
        if (instance == null) {
            synchronized (CampusRepository.class) {
                if (instance == null) {
                    instance = new CampusRepository();
                }
            }
        }
        return instance;
    }

    public synchronized void setRemoteDataSource(CampusDataSource remoteDataSource) {
        this.remoteDataSource = remoteDataSource;
    }

    public synchronized void setDataSource(CampusDataSource dataSource) {
        this.remoteDataSource = dataSource;
    }

    public synchronized void setForzarModoDemo(boolean forzar) {
        this.forzarModoDemo = forzar;
    }

    public synchronized boolean isForzarModoDemo() {
        return forzarModoDemo;
    }

    public synchronized boolean isUltimoLlamadoFueFallback() {
        return ultimoLlamadoFueFallback;
    }

    public synchronized String getUltimoMensajeError() {
        return ultimoMensajeError;
    }

    public synchronized boolean isModoDemoActivo() {
        return forzarModoDemo || remoteDataSource == null || ultimoLlamadoFueFallback;
    }

    // Interfaz funcional para ejecutar acciones contra el DataSource
    @FunctionalInterface
    public interface DataSourceAction<T> {
        T execute(CampusDataSource ds) throws Exception;
    }

    /**
     * Ejecuta una operación con estrategia Fallback:
     * 1. Si forzarModoDemo está activo o no hay remoteDataSource -> usa MockCampusDataSource directamente.
     * 2. Si hay remoteDataSource, intenta ejecutar la llamada remota.
     * 3. Si la llamada remota falla por red (IOException, SocketTimeoutException, ConnectException, etc.),
     *    captura el fallo, activa la bandera Fallback y devuelve los datos sintéticos de MockCampusDataSource.
     * 4. Si el error es de seguridad (401/403) o validación, NO hace fallback silencioso: propaga la excepción.
     */
    public synchronized <T> T ejecutarConFallback(DataSourceAction<T> action) throws Exception {
        if (forzarModoDemo || remoteDataSource == null) {
            this.ultimoLlamadoFueFallback = true;
            this.ultimoMensajeError = forzarModoDemo ? "Modo Demo forzado manualmente por el usuario" : "Sin origen remoto configurado";
            return action.execute(mockDataSource);
        }

        try {
            T resultado = action.execute(remoteDataSource);
            this.ultimoLlamadoFueFallback = false;
            this.ultimoMensajeError = "";
            return resultado;
        } catch (IOException e) {
            // Falla de conectividad de red / backend inaccesible -> activar contingencia segura
            this.ultimoLlamadoFueFallback = true;
            this.ultimoMensajeError = "Backend inaccesible (" + e.getClass().getSimpleName() + ": " + e.getMessage() + "). Activando datos de contingencia.";
            return action.execute(mockDataSource);
        }
    }

    // --- Métodos Síncronos con Fallback ---

    public Usuario login(String identificador, String password) throws Exception {
        return ejecutarConFallback(ds -> ds.autenticar(identificador, password));
    }

    public List<Curso> getCursos(String token) throws Exception {
        return ejecutarConFallback(ds -> ds.obtenerCursos(token));
    }

    public AsistenciaResumen getAsistencias(String token, String estudianteId) throws Exception {
        return ejecutarConFallback(ds -> ds.obtenerAsistencias(token, estudianteId));
    }

    public List<NotaCurso> getNotas(String token, String estudianteId) throws Exception {
        return ejecutarConFallback(ds -> ds.obtenerNotas(token, estudianteId));
    }

    public List<RecomendacionIA> getRecomendaciones(String token, String estudianteId) throws Exception {
        return ejecutarConFallback(ds -> ds.obtenerRecomendaciones(token, estudianteId));
    }

    public CarneDigital getCarneDigital(String token, String estudianteId) throws Exception {
        return ejecutarConFallback(ds -> ds.obtenerCarneDigital(token, estudianteId));
    }

    public pe.monitorcampus.android.model.InfoRutaCampus getRutasCampus(String token, String origen) throws Exception {
        return ejecutarConFallback(ds -> ds.obtenerRutasCampus(token, origen));
    }

    // --- Métodos Asíncronos para UI (Callbacks) ---

    public interface RepositoryCallback<T> {
        void onSuccess(T result, boolean esFallback);
        void onError(Exception error);
    }

    public <T> Future<?> ejecutarAsync(Callable<T> tarea, RepositoryCallback<T> callback) {
        return ioExecutor.submit(() -> {
            try {
                T res = tarea.call();
                boolean fallback = isUltimoLlamadoFueFallback();
                if (callback != null) {
                    callback.onSuccess(res, fallback);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e);
                }
            }
        });
    }

    public void shutdown() {
        ioExecutor.shutdown();
    }
}
