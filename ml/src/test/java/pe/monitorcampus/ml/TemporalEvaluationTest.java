package pe.monitorcampus.ml;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
class TemporalEvaluationTest {
    final Instant split=Instant.parse("2026-06-01T00:00:00Z");
    TemporalEvaluation.Observation row(String feature,String outcome) { return new TemporalEvaluation.Observation(Instant.parse(feature),Instant.parse(outcome)); }
    @Test void futureLabelCannotEnterTraining() { assertThrows(IllegalArgumentException.class,()->TemporalEvaluation.requireNoLeakage(List.of(row("2026-05-01T00:00:00Z","2026-06-02T00:00:00Z")),List.of(row("2026-06-01T00:00:00Z","2026-07-01T00:00:00Z")),split)); }
    @Test void outcomeFeaturesAreRejected() { assertThrows(IllegalArgumentException.class,()->TemporalEvaluation.requireNoLeakage(List.of(row("2026-05-03T00:00:00Z","2026-05-02T00:00:00Z")),List.of(row("2026-06-01T00:00:00Z","2026-07-01T00:00:00Z")),split)); }
    @Test void temporalPartitionsAreAccepted() { assertDoesNotThrow(()->TemporalEvaluation.requireNoLeakage(List.of(row("2026-05-01T00:00:00Z","2026-05-02T00:00:00Z")),List.of(row("2026-06-01T00:00:00Z","2026-07-01T00:00:00Z")),split)); }
}
