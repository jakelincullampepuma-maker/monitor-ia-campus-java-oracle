package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.ObjectDetector.Detections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static pe.monitorcampus.dl.ObjectCategory.BOTTLE;

class OnnxObjectDetectorIT {
    private static Path model;

    @BeforeAll
    static void requireExplicitModel() {
        String path = System.getProperty("dl.yolox.model");
        assertTrue(path != null && !path.isBlank(), "Provide the verified model using -Ddl.yolox.model");
        model = Path.of(path);
    }

    @Test
    void runsTheOfficialModelAndReturnsARealMatchingBottle() throws IOException {
        var scene = SyntheticObjects.test().getFirst();
        var image = scene.rgb();
        try (var detector = OnnxObjectDetector.open(model, 0.5)) {
            assertEquals("1.21.1", detector.engineVersion());
            var result = success(detector.detect(image));
            assertTrue(result.latencyNanos() > 0);
            var detections = result.value().detections();
            assertEquals(1, detections.size());
            var detection = detections.getFirst();
            assertEquals(BOTTLE, detection.category());
            assertTrue(detection.confidence().value() > 0.5);
            assertTrue(detection.box().x() + detection.box().width() <= image.width());
            assertTrue(detection.box().y() + detection.box().height() <= image.height());
            assertEquals(1, ObjectEvaluation.summarize(ObjectEvaluation.match(scene.labels(), detections)).tp());
        }
    }

    @Test
    void returnsAnEmptySuccessAndRejectsMissingInputWithoutLosingItsSession() throws IOException {
        var blank = SyntheticObjects.test().stream().filter(item -> item.labels().isEmpty()).findFirst().orElseThrow();
        try (var detector = OnnxObjectDetector.open(model, 0.5)) {
            assertThrows(NullPointerException.class, () -> detector.detect(null));
            assertTrue(success(detector.detect(blank.rgb())).value().detections().isEmpty());
        }
    }

    @Test
    void repeatsClosesIdempotentlyAndReopens() throws IOException {
        var image = SyntheticObjects.test().getFirst().rgb();
        var original = OnnxObjectDetector.open(model, 0.5);
        Detections expected;
        try (original) {
            assertTrue(original.isOpen());
            expected = success(original.detect(image)).value();
            assertFalse(expected.detections().isEmpty());
            for (int i = 0; i < 3; i++) {
                assertEquals(expected, success(original.detect(image)).value());
            }
        }
        original.close();
        assertFalse(original.isOpen());
        assertEquals(new InferenceResult.Failure<Detections>(InferenceResult.FailureReason.UNAVAILABLE, 0),
                original.detect(image));
        try (var reopened = OnnxObjectDetector.open(model, 0.5)) {
            assertEquals(expected, success(reopened.detect(image)).value());
        }
    }

    private static InferenceResult.Success<Detections> success(InferenceResult<Detections> result) {
        assertInstanceOf(InferenceResult.Success.class, result);
        return (InferenceResult.Success<Detections>) result;
    }
}
