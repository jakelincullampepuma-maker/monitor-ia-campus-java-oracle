package pe.monitorcampus.dl.emoscan;

import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static pe.monitorcampus.dl.EmotionCandidate.Expression.FROWN;
import static pe.monitorcampus.dl.EmotionCandidate.Expression.SMILE;

class ExpressionMetricsTest {
    @Test
    void countsWrongLabelsAndAbstentionUsingTheDocumentedDenominators() {
        var metrics = new ExpressionMetrics();
        metrics.add(Optional.of(SMILE), Optional.of(SMILE));
        metrics.add(Optional.of(SMILE), Optional.empty());
        metrics.add(Optional.of(FROWN), Optional.of(SMILE));
        metrics.add(Optional.empty(), Optional.empty());
        metrics.add(Optional.empty(), Optional.of(SMILE));

        assertEquals(5, metrics.total());
        assertEquals(1, metrics.count(SMILE.ordinal(), ExpressionMetrics.ABSTENTION));
        assertEquals(2, metrics.columnTotal(ExpressionMetrics.ABSTENTION));
        assertEquals(1.0 / 3, metrics.labelledAccuracy());
        assertEquals(3.0 / 5, metrics.coverage());
        assertEquals(1.0 / 3, metrics.precision(SMILE.ordinal()));
        assertEquals(0.5, metrics.recall(SMILE.ordinal()));
        assertEquals(0.4, metrics.f1(SMILE.ordinal()));
    }

    @Test
    void keepsMissingDenominatorsUndefined() {
        var metrics = new ExpressionMetrics();
        assertTrue(Double.isNaN(metrics.precision(FROWN.ordinal())));
        assertTrue(Double.isNaN(metrics.recall(FROWN.ordinal())));
        assertTrue(Double.isNaN(metrics.f1(FROWN.ordinal())));
        assertTrue(Double.isNaN(metrics.labelledAccuracy()));
        assertTrue(Double.isNaN(metrics.coverage()));
    }
}
