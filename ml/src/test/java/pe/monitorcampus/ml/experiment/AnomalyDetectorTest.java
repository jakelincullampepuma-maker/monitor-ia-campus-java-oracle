package pe.monitorcampus.ml.experiment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class AnomalyDetectorTest {
    private final java.util.List<AcademicDataset.Row> rows=AcademicDataset.generate(AcademicDataset.SEED);
    private java.util.List<AcademicDataset.Row> train(){return rows.stream().filter(r->r.split()==AcademicDataset.Split.TRAIN).toList();}
    @Test void rejectsOtherPartitions(){assertThrows(IllegalArgumentException.class,()->AnomalyDetector.fit(rows));}
    @Test void thresholdIsReproducible(){assertEquals(AnomalyDetector.fit(train()).threshold(),AnomalyDetector.fit(train()).threshold(),1e-12);}
    @Test void trainingCalibration(){var m=AnomalyDetector.fit(train());long alerts=train().stream().filter(r->m.inspect(r.features()).distanceFlag()).count();assertTrue(alerts<=18);}
    @Test void rejectsBadInputs(){var m=AnomalyDetector.fit(train());assertThrows(IllegalArgumentException.class,()->m.inspect(new double[]{.1,.9,15}));assertThrows(IllegalArgumentException.class,()->m.inspect(new double[]{.8,.1,Double.NaN}));}
    @Test void challengeContains24Injections(){var c=AnomalyDetector.challenge(rows,AcademicDataset.Split.TEST);assertEquals(120,c.size());assertEquals(24,c.stream().filter(AnomalyDetector.Case::injected).count());assertThrows(IllegalArgumentException.class,()->AnomalyDetector.challenge(rows,AcademicDataset.Split.TRAIN));}
    @Test void candidateFindsDiscordantPattern(){var m=AnomalyDetector.fit(train());assertTrue(m.inspect(new double[]{.98,.85,19}).distanceFlag());}
    @Test void confusionCountsAndRates(){var c=AnomalyDetector.challenge(rows,AcademicDataset.Split.TEST);var m=AnomalyDetector.fit(train()).evaluate(c,true);assertEquals(24,m.tp()+m.fn());assertEquals(96,m.tn()+m.fp());assertTrue(m.recall()>=0&&m.recall()<=1);assertTrue(m.falsePositiveRate()>=0&&m.falsePositiveRate()<=1);}
    @Test void export(@TempDir Path dir)throws Exception{Path csv=dir.resolve("data.csv");AcademicDataset.write(csv,rows);Path out=dir.resolve("out");AnomalyDemo.main(new String[]{csv.toString(),out.toString()});assertEquals(5,Files.readAllLines(out.resolve("metricas_anomalias.csv")).size());assertEquals(241,Files.readAllLines(out.resolve("revision_sintetica.csv")).size());assertTrue(Files.readString(out.resolve("revision_sintetica.csv")).contains("REVISION_HUMANA"));}
}
