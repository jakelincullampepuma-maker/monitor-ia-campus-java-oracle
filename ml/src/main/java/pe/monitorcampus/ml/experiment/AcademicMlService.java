package pe.monitorcampus.ml.experiment;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/** Proposed I2 boundary. Call only with data authorized by the application layer. */
public interface AcademicMlService {
    String VERSION = "i2-tribuo-4.3.2-v1";
    record Features(double asistencia_ratio, double tardanzas_ratio, double promedio_notas) implements Serializable {
        public Features {
            if (!Double.isFinite(asistencia_ratio) || !Double.isFinite(tardanzas_ratio) || !Double.isFinite(promedio_notas)
                    || asistencia_ratio < 0 || asistencia_ratio > 1 || tardanzas_ratio < 0 || tardanzas_ratio > asistencia_ratio
                    || promedio_notas < 0 || promedio_notas > 20) throw new IllegalArgumentException("Variables academicas invalidas");
        }
        public double[] vector() { return new double[]{asistencia_ratio,tardanzas_ratio,promedio_notas}; }
    }
    record Prediction(String modelo_version, String estado, double promedio_futuro, String clase,
                      int cluster, boolean revision_docente, double distancia, String explicacion) implements Serializable { }
    record Evaluation(String modelo_version, String particion, int n, double mae, double rmse, Double r2,
                      double mae_media, double mae_persistencia, int tp, int tn, int fp, int fn,
                      double accuracy, double precision, double recall, double f1, double accuracy_persistencia,
                      Double silhouette) implements Serializable { }
    record Recommendation(long id, long curso_id, long estudiante_id, String titulo, String explicacion,
                          String origen, String recurso_uri, String modelo_version) implements Serializable { }
    interface Trained {
        Prediction predict(Features features);
        Evaluation evaluate(List<AcademicDataset.Row> rows);
        LocalDate trainingOutcomeEnd();
    }
    Trained train(List<AcademicDataset.Row> training);
    List<Recommendation> recommend(List<ContentRecommender.Resource> authorizedCatalog,
        ContentRecommender.Profile authorizedProfile, int topN, ContentRecommender.Mode mode);
}
