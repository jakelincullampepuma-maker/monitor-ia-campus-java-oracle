package pe.monitorcampus.ml;
import java.time.Instant;
import java.util.List;
public final class TemporalEvaluation {
    public record Observation(Instant featureCutoff, Instant outcomeAt) { }
    public static void requireNoLeakage(List<Observation> train, List<Observation> test, Instant split) {
        if (train.isEmpty() || test.isEmpty()) throw new IllegalArgumentException("Both partitions are required");
        for (var row : train) if (!row.featureCutoff().isBefore(row.outcomeAt()) || !row.outcomeAt().isBefore(split))
            throw new IllegalArgumentException("Training leaks future information");
        for (var row : test) if (!row.featureCutoff().isBefore(row.outcomeAt()) || row.featureCutoff().isBefore(split))
            throw new IllegalArgumentException("Invalid temporal test partition");
    }
    private TemporalEvaluation() { }
}
