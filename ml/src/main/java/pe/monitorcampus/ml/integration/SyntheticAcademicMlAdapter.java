package pe.monitorcampus.ml.integration;

import java.util.List;
import pe.monitorcampus.application.ModelAvailability;
import pe.monitorcampus.application.SyntheticAcademicMlPort;
import pe.monitorcampus.ml.experiment.*;

/** No Spring annotation/startup training/JDBC. Uses the existing I2 corpus, seed and service unchanged. */
public final class SyntheticAcademicMlAdapter implements SyntheticAcademicMlPort {
    private AcademicMlService.Trained fitted;
    private List<AcademicDataset.Row> testRows = List.of();
    private boolean closed;
    @Override public synchronized ModelAvailability availability() {
        return fitted == null ? ModelAvailability.pending("ml")
            : new ModelAvailability("ml", ModelAvailability.State.EXPERIMENTAL, false);
    }
    @Override public synchronized void prepareSyntheticExperiment() {
        if (closed) throw new IllegalStateException("Synthetic laboratory closed");
        if (fitted != null) return;
        var rows = AcademicDataset.generate(AcademicDataset.SEED);
        var training = rows.stream().filter(row -> row.split() == AcademicDataset.Split.TRAIN).toList();
        fitted = new TribuoAcademicMlService().train(training);
        testRows = rows.stream().filter(row -> row.split() == AcademicDataset.Split.TEST).toList();
    }
    @Override public synchronized Prediction predictSyntheticTestSample(int index) {
        if (fitted == null || closed) throw new IllegalStateException("Synthetic laboratory not prepared");
        if (index < 0 || index >= testRows.size()) throw new IllegalArgumentException("Invalid synthetic sample");
        var row = testRows.get(index);
        var prediction = fitted.predict(new AcademicMlService.Features(row.attendance(), row.lateness(), row.grade()));
        return new Prediction(prediction.modelo_version(),prediction.estado(),prediction.promedio_futuro(),prediction.clase(),
            prediction.cluster(),prediction.revision_docente(),prediction.distancia(),prediction.explicacion());
    }
    @Override public synchronized void close() { fitted=null;testRows=List.of();closed=true; }
}
