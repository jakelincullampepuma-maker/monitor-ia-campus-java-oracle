package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.FaceDetector.Detection;
import pe.monitorcampus.dl.FaceDetector.Detections;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.SyntheticImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnnxFaceDetectorIT {
    private static Path model;
    private static List<SyntheticFaces.Scene> scenes;

    @BeforeAll
    static void requireLocalFixture() {
        String path = System.getProperty("dl.yunet.model");
        assertTrue(path != null && !path.isBlank(), "Supply the verified model as -Ddl.yunet.model");
        model = Path.of(path);
        scenes = SyntheticFaces.scenes();
    }

    @Test
    void detectsSyntheticFacesAndReturnsSuccessEmptyOnTheNegative() throws IOException {
        try (var detector = OnnxFaceDetector.open(model)) {
            assertEquals("1.21.1", detector.engineVersion());
            for (var scene : scenes) {
                SyntheticImage image = SyntheticFaces.raster(scene.image());
                var detections = detect(detector, image);
                // El recorte se observa como caso de evaluación y puede quedar sin detección.
                if (!scene.name().equals("04-parcial")) {
                    assertEquals(scene.reference().size(), detections.size());
                    for (var reference : scene.reference()) {
                        assertTrue(detections.stream().anyMatch(hit -> FaceDetectionDemo.iou(hit.box(), reference) >= 0.5));
                    }
                }
                for (Detection result : detections) {
                    assertTrue(result.box().fitsWithin(image));
                    assertTrue(result.confidence().value() >= YuNetPipeline.SCORE_THRESHOLD);
                }
            }
        }
    }

    @Test
    void repeatsClosesAndReopensInTheSameProcess() throws IOException {
        SyntheticImage positive = SyntheticFaces.raster(scenes.getFirst().image());
        var detector = OnnxFaceDetector.open(model);
        List<Detection> expected;
        try (detector) {
            assertTrue(detector.isOpen());
            expected = detect(detector, positive);
            assertFalse(expected.isEmpty());
            for (int i = 0; i < 5; i++) {
                assertEquals(expected, detect(detector, positive));
            }
        }
        detector.close();
        assertFalse(detector.isOpen());
        assertEquals(new InferenceResult.Failure<Detections>(InferenceResult.FailureReason.UNAVAILABLE, 0),
                detector.detect(positive));
        try (var reopened = OnnxFaceDetector.open(model)) {
            assertEquals(expected, detect(reopened, positive));
        }
    }

    @Test
    void rejectsNullInputAndStillAcceptsTheNextImage() throws IOException {
        try (var detector = OnnxFaceDetector.open(model)) {
            assertThrows(NullPointerException.class, () -> detector.detect(null));
            assertFalse(detect(detector, SyntheticFaces.raster(scenes.getFirst().image())).isEmpty());
        }
    }

    private static List<Detection> detect(OnnxFaceDetector detector, SyntheticImage image) {
        InferenceResult<Detections> result = detector.detect(image);
        assertInstanceOf(InferenceResult.Success.class, result);
        return ((InferenceResult.Success<Detections>) result).value().detections();
    }
}
