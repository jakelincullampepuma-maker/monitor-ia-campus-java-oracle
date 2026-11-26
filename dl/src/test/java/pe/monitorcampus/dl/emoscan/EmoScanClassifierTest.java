package pe.monitorcampus.dl.emoscan;

import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.EmotionCandidate.Expression;
import pe.monitorcampus.dl.EmotionCandidate.Prediction;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.SyntheticImage;
import pe.monitorcampus.dl.emoscan.SyntheticExpressions.Kind;
import pe.monitorcampus.dl.emoscan.SyntheticExpressions.Split;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmoScanClassifierTest {
    private static EmoScanClassifier classifier;

    @BeforeAll
    static void fitArtificialModel() {
        classifier = EmoScanClassifier.train();
    }

    @Test
    void executesTheTrainedNetworkForAllThreeExpressions() {
        var validation = SyntheticExpressions.generate(Split.VALIDATION);
        for (Expression label : Expression.values()) {
            var sample = validation.stream().filter(item -> item.label().equals(Optional.of(label))).findFirst().orElseThrow();
            var result = success(classifier.evaluate(sample.image()));
            var prediction = result.value().orElseThrow();
            assertEquals(label, prediction.expression());
            assertTrue(prediction.confidence().value() >= classifier.policy().minimum());
            assertTrue(prediction.confidence().value() <= 1.0);
            assertTrue(result.latencyNanos() >= 0);
        }
    }

    @Test
    void abstainsOnOpposingGeometriesPartialFacesAndScenesWithoutAFace() {
        var validation = SyntheticExpressions.generate(Split.VALIDATION);
        for (var sample : validation) {
            if (sample.kind() != Kind.LABELLED) {
                assertTrue(success(classifier.evaluate(sample.image())).value().isEmpty(), sample.id());
            }
        }
        assertTrue(success(classifier.evaluate(new SyntheticImage(64, 64, new byte[4096]))).value().isEmpty());
    }

    @Test
    void validatesInputAndKeepsTheModelUsableAfterRejection() {
        assertThrows(NullPointerException.class, () -> classifier.evaluate(null));
        assertThrows(IllegalArgumentException.class, () -> classifier.evaluate(new SyntheticImage(1, 1, new byte[1])));
        assertTrue(success(classifier.evaluate(SyntheticExpressions.generate(Split.VALIDATION).getFirst().image()))
                .value().isPresent());
    }

    @Test
    void rebuildingFromScratchPreservesPolicyAndPredictions() {
        var rebuilt = EmoScanClassifier.train();
        assertEquals(classifier.policy(), rebuilt.policy());
        for (var sample : SyntheticExpressions.generate(Split.VALIDATION)) {
            assertEquals(success(classifier.evaluate(sample.image())).value(), success(rebuilt.evaluate(sample.image())).value());
        }
    }

    @Test
    void cropsNormalizesUnsignedPixelsAndKeepsTheMeasuredCropInBounds() {
        float[] grid = ExpressionGeometry.normalize(new byte[] {0, 0, (byte) 128, (byte) 255}, 4,
                new BoundingBox(2, 0, 2, 1));
        assertEquals(48 * 48, grid.length);
        assertEquals(128 / 255f, grid[0]);
        assertEquals(1.0f, grid[47]);
        var source = SyntheticExpressions.generate(Split.VALIDATION).getFirst().image();
        assertTrue(ExpressionGeometry.extract(source).orElseThrow().box().fitsWithin(source));
    }

    private static InferenceResult.Success<Optional<Prediction>> success(
            InferenceResult<Optional<Prediction>> result) {
        assertInstanceOf(InferenceResult.Success.class, result);
        return (InferenceResult.Success<Optional<Prediction>>) result;
    }
}
