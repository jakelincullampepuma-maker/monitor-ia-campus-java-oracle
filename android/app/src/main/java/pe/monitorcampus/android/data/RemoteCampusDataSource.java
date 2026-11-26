package pe.monitorcampus.android.data;

import java.util.List;
import pe.monitorcampus.android.model.*;
import pe.monitorcampus.client.*;

/** Real v1 reads only. Rich prototype models stay in the explicitly selected demo source. */
public final class RemoteCampusDataSource implements CampusDataSource {
    private final String baseUrl;
    private final AcademicApiClient api;
    public RemoteCampusDataSource(String baseUrl) { this(baseUrl,false); }
    public RemoteCampusDataSource(String baseUrl,boolean localDebug) {
        this(baseUrl,new AcademicApiClient(new UrlConnectionAcademicTransport(baseUrl,localDebug
            ? UrlConnectionAcademicTransport.Mode.LOCAL_TEST_ONLY : UrlConnectionAcademicTransport.Mode.HTTPS_REQUIRED),new AcademicSession()));
    }
    public RemoteCampusDataSource(String baseUrl,AcademicApiClient api) {
        if(baseUrl==null || baseUrl.isEmpty())throw new IllegalArgumentException("Origen requerido");
        this.baseUrl=baseUrl.endsWith("/")?baseUrl:baseUrl+"/";this.api=java.util.Objects.requireNonNull(api);
    }
    public String getBaseUrl(){return baseUrl;}
    @Override public boolean esModoDemo(){return false;}
    @Override public Usuario autenticar(String identifier,String password) {
        api.login(identifier,password);
        // No JWT, inferred profile ID or invented full name travels through an Activity Intent.
        return new Usuario(null,identifier,null,api.session().roleForDisplay(),null,false,api.session().isDemoSource());
    }
    public boolean sesionActiva(){return api.session().active();}
    public boolean backendPruebas(){return api.session().isDemoSource();}
    public void cerrarSesion(){api.session().clear();}
    public AcademicApiClient.Page<AcademicApiClient.Course> cursos(long after,int limit,Boolean active){return api.courses(after,limit,active);}
    public AcademicApiClient.Page<AcademicApiClient.Grade> notas(long course,long after,int limit){return api.ownGrades(course,after,limit);}
    public AcademicApiClient.Page<AcademicApiClient.Attendance> asistencias(long course,long after,int limit){return api.ownAttendance(course,after,limit);}
    public AcademicApiClient.Page<AcademicApiClient.Grade> notasDocente(long course,long student,long after,int limit){return api.studentGrades(course,student,after,limit);}
    public AcademicApiClient.Page<AcademicApiClient.Attendance> asistenciasDocente(long course,long student,long after,int limit){return api.studentAttendance(course,student,after,limit);}

    // Legacy UI is demo-only. Do not invent missing credits, schedules, profile or aggregate records.
    @Override public List<Curso> obtenerCursos(String ignored){throw new AcademicFailure(400);}
    @Override public List<NotaCurso> obtenerNotas(String ignored,String actor){throw new AcademicFailure(400);}
    @Override public AsistenciaResumen obtenerAsistencias(String ignored,String actor){throw new AcademicFailure(400);}
    @Override public List<RecomendacionIA> obtenerRecomendaciones(String ignored,String actor){throw new AcademicFailure(503);}
    @Override public CarneDigital obtenerCarneDigital(String ignored,String actor){throw new AcademicFailure(503);}
    @Override public InfoRutaCampus obtenerRutasCampus(String ignored,String origin){throw new AcademicFailure(503);}
}
