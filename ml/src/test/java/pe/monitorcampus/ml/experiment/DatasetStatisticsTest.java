package pe.monitorcampus.ml.experiment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class DatasetStatisticsTest {
    @Test void reproducibleDataset() {
        var rows = AcademicDataset.generate(AcademicDataset.SEED);
        assertEquals(600, rows.size());
        assertEquals(rows, AcademicDataset.generate(AcademicDataset.SEED));
        assertNotEquals(rows, AcademicDataset.generate(42));
    }
    @Test void partitionSizesAndChronology() {
        var rows = AcademicDataset.generate(42);
        assertEquals(360, rows.stream().filter(r -> r.split() == AcademicDataset.Split.TRAIN).count());
        assertEquals(120, rows.stream().filter(r -> r.split() == AcademicDataset.Split.VALIDATION).count());
        assertEquals(120, rows.stream().filter(r -> r.split() == AcademicDataset.Split.TEST).count());
        assertDoesNotThrow(() -> AcademicDataset.validatePartitions(rows));
    }
    @Test void rejectsDuplicateIds() {
        var rows = new ArrayList<>(AcademicDataset.generate(42));
        rows.add(rows.getFirst());
        assertThrows(IllegalArgumentException.class, () -> AcademicDataset.validatePartitions(rows));
    }
    @Test void csvRoundTrip(@TempDir Path dir) throws Exception {
        var rows = AcademicDataset.generate(42);
        var path = dir.resolve("test.csv");
        AcademicDataset.write(path, rows);
        assertEquals(rows, AcademicDataset.read(path));
    }
    @Test void manualStatistics() {
        var s = DescriptiveStatistics.summarize(new double[]{1,2,3,4,5});
        assertEquals(3,s.mean(),1e-12); assertEquals(3,s.median(),1e-12);
        assertEquals(2,s.q1(),1e-12); assertEquals(4,s.q3(),1e-12);
        assertEquals(2.5,s.variance(),1e-12);
        assertEquals(Math.sqrt(2.5),s.standardDeviation(),1e-12);
    }
    @Test void invalidMissingValuesRejected() {
        assertThrows(IllegalArgumentException.class, () -> DescriptiveStatistics.summarize(new double[]{1,Double.NaN}));
    }
    @Test void histogramIncludesLastEdge() {
        assertArrayEquals(new int[]{2,3}, DescriptiveStatistics.histogram(new double[]{0,.25,.5,.75,1},0,1,2));
        assertEquals(5,Arrays.stream(DescriptiveStatistics.histogram(new double[]{0,.25,.5,.75,1},0,1,2)).sum());
    }
    @Test void outliersFlaggedNotRemoved() {
        var s = DescriptiveStatistics.summarize(new double[]{1,1,1,1,20});
        assertEquals(1,s.outliers()); assertEquals(5,s.count());
    }
}
