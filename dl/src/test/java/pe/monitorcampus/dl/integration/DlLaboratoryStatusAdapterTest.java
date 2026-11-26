package pe.monitorcampus.dl.integration;

import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.LaboratoryStatusQueries;
import pe.monitorcampus.application.ModelAvailability;
import pe.monitorcampus.dl.lab.SyntheticLaboratory;
import static org.junit.jupiter.api.Assertions.*;

class DlLaboratoryStatusAdapterTest {
    @Test void statusPortDoesNotLoadOrActivateAnyOfTheFiveComponents() {
        try (var laboratory = new SyntheticLaboratory()) {
            LaboratoryStatusQueries port = new DlLaboratoryStatusAdapter(laboratory);
            var statuses = port.statuses();
            assertEquals(5, statuses.size());
            assertEquals(5, statuses.stream().map(LaboratoryStatusQueries.Status::component).distinct().count());
            for (var status : statuses) {
                assertEquals(LaboratoryStatusQueries.State.NOT_LOADED, status.state());
                assertTrue(status.issue().isEmpty());
                assertEquals(ModelAvailability.State.PENDING, status.availability().state());
                assertFalse(status.availability().activated());
            }
            assertThrows(UnsupportedOperationException.class, () -> statuses.clear());
        }
    }
    @Test void lifecycleRemainsWithTheOwnerAndClosedComponentsCannotAppearReady() {
        var laboratory = new SyntheticLaboratory();
        var port = new DlLaboratoryStatusAdapter(laboratory);
        laboratory.close();
        assertTrue(port.statuses().stream().allMatch(status ->
            status.state() == LaboratoryStatusQueries.State.CLOSED && !status.availability().activated()));
        assertThrows(NullPointerException.class, () -> new DlLaboratoryStatusAdapter(null));
    }
}
