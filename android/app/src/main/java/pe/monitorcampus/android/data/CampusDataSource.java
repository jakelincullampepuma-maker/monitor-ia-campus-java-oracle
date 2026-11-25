package pe.monitorcampus.android.data;

import java.util.List;
import pe.monitorcampus.android.model.AsistenciaResumen;
import pe.monitorcampus.android.model.CarneDigital;
import pe.monitorcampus.android.model.Curso;
import pe.monitorcampus.android.model.InfoRutaCampus;
import pe.monitorcampus.android.model.NotaCurso;
import pe.monitorcampus.android.model.RecomendacionIA;
import pe.monitorcampus.android.model.Usuario;

public interface CampusDataSource {
    Usuario autenticar(String identificador, String password) throws Exception;
    List<Curso> obtenerCursos(String token) throws Exception;
    AsistenciaResumen obtenerAsistencias(String token, String estudianteId) throws Exception;
    List<NotaCurso> obtenerNotas(String token, String estudianteId) throws Exception;
    List<RecomendacionIA> obtenerRecomendaciones(String token, String estudianteId) throws Exception;
    CarneDigital obtenerCarneDigital(String token, String estudianteId) throws Exception;
    InfoRutaCampus obtenerRutasCampus(String token, String origen) throws Exception;
    boolean esModoDemo();
}
