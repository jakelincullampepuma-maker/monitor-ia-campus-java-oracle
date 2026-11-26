package pe.monitorcampus.ml.experiment;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** First compatibility gate: real training and inference with Tribuo 4.3.2. */
class TribuoModelsTest {
    private final List<AcademicDataset.Row> rows = AcademicDataset.generate(AcademicDataset.SEED);
    private final List<AcademicDataset.Row> train = rows.stream().filter(r -> r.split() == AcademicDataset.Split.TRAIN).toList();
    private final List<AcademicDataset.Row> validation = rows.stream().filter(r -> r.split() == AcademicDataset.Split.VALIDATION).toList();
    @Test void trainKMeans() {
        var model = TribuoModels.trainClustering(train, 2);
        var labels = validation.stream().mapToInt(model::predict).toArray();
        assertTrue(Arrays.stream(labels).allMatch(i -> i >= 0 && i < 2));
        assertEquals(2, Arrays.stream(labels).distinct().count());
        double silhouette = KMeans.silhouette(validation.stream().map(r -> model.scaler().transform(r.features())).toArray(double[][]::new), labels, 2);
        assertTrue(Double.isFinite(silhouette));
        System.out.printf(Locale.ROOT, "TRIBUO K-MEANS | validacion n=%d | silhouette=%.6f%n", labels.length, silhouette);
    }
    @Test void trainRegression() {
        var model = TribuoModels.trainRegression(train);
        double mae = validation.stream().mapToDouble(r -> Math.abs(r.futureGrade() - model.predict(r))).average().orElseThrow();
        assertTrue(Double.isFinite(mae));
        assertTrue(mae >= 0 && mae <= 20);
        System.out.printf(Locale.ROOT, "TRIBUO REGRESION | validacion n=%d | MAE=%.6f%n", validation.size(), mae);
    }
    @Test void trainTree() {
        var model = TribuoModels.trainTree(train, 1);
        long correct = 0;
        for (var r : validation) {
            String prediction = model.predict(r);
            assertTrue(Set.of("GE_11", "LT_11").contains(prediction));
            if (prediction.equals(r.futureGrade() >= 11 ? "GE_11" : "LT_11")) correct++;
        }
        System.out.printf(Locale.ROOT, "TRIBUO CART | validacion n=%d | accuracy=%.6f%n", validation.size(), correct / (double)validation.size());
    }
    @Test void rejectFuturePartitionsDuringTraining() {
        assertThrows(IllegalArgumentException.class, () -> TribuoModels.trainClustering(validation, 2));
        assertThrows(IllegalArgumentException.class, () -> TribuoModels.trainRegression(validation));
        assertThrows(IllegalArgumentException.class, () -> TribuoModels.trainTree(validation, 1));
    }
}
