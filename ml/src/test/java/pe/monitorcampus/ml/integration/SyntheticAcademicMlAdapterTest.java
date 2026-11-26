package pe.monitorcampus.ml.integration;

import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.ModelAvailability;
import pe.monitorcampus.ml.experiment.AcademicMlService;
import static org.junit.jupiter.api.Assertions.*;

class SyntheticAcademicMlAdapterTest {
    @Test void trainingIsExplicitAndUsesThePublishedI2ModelOnlyOnSyntheticFixtures() {
        try (var adapter = new SyntheticAcademicMlAdapter()) {
            assertEquals(ModelAvailability.State.PENDING,adapter.availability().state());
            assertThrows(IllegalStateException.class,()->adapter.predictSyntheticTestSample(0));
            adapter.prepareSyntheticExperiment();
            var result=adapter.predictSyntheticTestSample(0);
            assertEquals(AcademicMlService.VERSION,result.version());
            assertEquals("EXPERIMENTAL",result.state());
            assertTrue(Double.isFinite(result.futureGrade()));
            assertFalse(adapter.availability().activated());
            assertEquals(result,adapter.predictSyntheticTestSample(0));
            assertThrows(IllegalArgumentException.class,()->adapter.predictSyntheticTestSample(-1));
        }
    }
    @Test void closedLaboratoryCannotTrainOrPredict() {
        var adapter=new SyntheticAcademicMlAdapter();adapter.close();
        assertThrows(IllegalStateException.class,adapter::prepareSyntheticExperiment);
        assertThrows(IllegalStateException.class,()->adapter.predictSyntheticTestSample(0));
        assertFalse(adapter.availability().activated());
    }
}
