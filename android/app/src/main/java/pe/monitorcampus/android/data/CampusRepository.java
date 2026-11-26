package pe.monitorcampus.android.data;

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
        cerrarSesion();
        this.remoteDataSource = remoteDataSource;
        this.ultimoLlamadoFueFallback=false;this.ultimoMensajeError="";
    }

    public synchronized void setDataSource(CampusDataSource dataSource) {
        setRemoteDataSource(dataSource);
    }

    public synchronized void setForzarModoDemo(boolean forzar) {
        if(forzarModoDemo!=forzar)cerrarSesion();
        this.forzarModoDemo = forzar;
        this.ultimoLlamadoFueFallback=false;this.ultimoMensajeError="";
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
        return forzarModoDemo;
    }

    // Interfaz funcional para ejecutar acciones contra el DataSource
    @FunctionalInterface
    public interface DataSourceAction<T> {
        T execute(CampusDataSource ds) throws Exception;
    }

    /** Historical method name retained for the demo UI. There is NO network/error fallback. */
    public synchronized <T> T ejecutarConFallback(DataSourceAction<T> action) throws Exception {
        if (forzarModoDemo) {
            this.ultimoLlamadoFueFallback = true;
            this.ultimoMensajeError = "DEMO explicito: solo datos sinteticos locales";
            return action.execute(mockDataSource);
        }
        this.ultimoLlamadoFueFallback=false;
        if(remoteDataSource==null || remoteDataSource.esModoDemo())throw new pe.monitorcampus.client.AcademicFailure(503);
        try {
            T resultado = action.execute(remoteDataSource);
            this.ultimoLlamadoFueFallback = false;
            this.ultimoMensajeError = "";
            return resultado;
        } catch (Exception e) {
            this.ultimoMensajeError="Servicio real no disponible; no se sustituyeron datos.";
            throw e;
        }
    }

    // --- Métodos Síncronos con Fallback ---

    public Usuario login(String identificador, String password) throws Exception {
        return ejecutarConFallback(ds -> ds.autenticar(identificador, password));
    }

    private synchronized RemoteCampusDataSource real() {
        if(forzarModoDemo || !(remoteDataSource instanceof RemoteCampusDataSource real))throw new pe.monitorcampus.client.AcademicFailure(503);
        return real;
    }
    public synchronized void cerrarSesion(){
        if(remoteDataSource instanceof RemoteCampusDataSource real)real.cerrarSesion();
    }
    public synchronized boolean sesionAcademicaActiva(){return !forzarModoDemo && remoteDataSource instanceof RemoteCampusDataSource real && real.sesionActiva();}
    public synchronized boolean sesionRealActiva(){return sesionAcademicaActiva() && !real().backendPruebas();}
    public boolean backendPruebas(){return real().backendPruebas();}
    public pe.monitorcampus.client.AcademicApiClient.Page<pe.monitorcampus.client.AcademicApiClient.Course> cursos(long after,int limit,Boolean active){return real().cursos(after,limit,active);}
    public pe.monitorcampus.client.AcademicApiClient.Page<pe.monitorcampus.client.AcademicApiClient.Grade> notas(long course,long after,int limit){return real().notas(course,after,limit);}
    public pe.monitorcampus.client.AcademicApiClient.Page<pe.monitorcampus.client.AcademicApiClient.Attendance> asistencias(long course,long after,int limit){return real().asistencias(course,after,limit);}
    public pe.monitorcampus.client.AcademicApiClient.Page<pe.monitorcampus.client.AcademicApiClient.Grade> notasDocente(long course,long student,long after,int limit){return real().notasDocente(course,student,after,limit);}
    public pe.monitorcampus.client.AcademicApiClient.Page<pe.monitorcampus.client.AcademicApiClient.Attendance> asistenciasDocente(long course,long student,long after,int limit){return real().asistenciasDocente(course,student,after,limit);}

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
