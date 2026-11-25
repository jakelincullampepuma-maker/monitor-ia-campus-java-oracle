package pe.monitorcampus.dl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class InferenceValuesTest {
    @Test
    void syntheticImagePreservesDimensionsAndCopiesPixelsInBothDirections() {
        byte[] input = {0, 64, (byte) 128, (byte) 255};
        var image = new SyntheticImage(2, 2, input);
        input[0] = 42;
        byte[] returned = image.pixels();
        returned[1] = 42;

        assertEquals(2, image.width());
        assertEquals(2, image.height());
        assertArrayEquals(new byte[] {0, 64, (byte) 128, (byte) 255}, image.pixels());
    }

    @Test
    void syntheticImageRejectsNullPixelsAndInvalidDimensions() {
        assertThrows(NullPointerException.class, () -> new SyntheticImage(1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new SyntheticImage(0, 1, new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new SyntheticImage(1, -1, new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new SyntheticImage(2, 2, new byte[3]));
        assertThrows(IllegalArgumentException.class,
                () -> new SyntheticImage(65_536, 65_536, new byte[0]));
    }

    @Test
    void boxFitsWithExclusiveEdgesAndRejectsBoxesOutsideTheImage() {
        var image = new SyntheticImage(3, 2, new byte[6]);

        assertTrue(new BoundingBox(0, 0, 3, 2).fitsWithin(image));
        assertTrue(new BoundingBox(2, 1, 1, 1).fitsWithin(image));
        assertFalse(new BoundingBox(2, 1, 2, 1).fitsWithin(image));
        assertFalse(new BoundingBox(2, 1, 1, 2).fitsWithin(image));
        assertThrows(NullPointerException.class, () -> new BoundingBox(0, 0, 1, 1).fitsWithin(null));
    }

    @Test
    void boxRejectsNegativeOriginNonPositiveSizeAndOverflow() {
        assertThrows(IllegalArgumentException.class, () -> new BoundingBox(-1, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BoundingBox(0, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BoundingBox(0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new BoundingBox(0, 0, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> new BoundingBox(Integer.MAX_VALUE, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BoundingBox(0, Integer.MAX_VALUE, 1, 1));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, 0.5, 1.0})
    void scoreAcceptsFiniteValuesInClosedRange(double value) {
        assertEquals(value, new Score(value).value());
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.01, 1.01, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY})
    void scoreRejectsInvalidValues(double value) {
        assertThrows(IllegalArgumentException.class, () -> new Score(value));
    }

    @Test
    void resultRejectsNullPayloadsAndNegativeLatencies() {
        assertThrows(NullPointerException.class, () -> new InferenceResult.Success<>(null, 0));
        assertThrows(NullPointerException.class, () -> new InferenceResult.Failure<>(null, 0));
        assertThrows(IllegalArgumentException.class, () -> new InferenceResult.Success<>(new Score(1), -1));
        assertThrows(IllegalArgumentException.class,
                () -> new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, -1));
        assertEquals(0L, new InferenceResult.Success<>(new Score(0), 0).latencyNanos());
        assertEquals(0L, new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0).latencyNanos());
    }

    @Test
    void detectionsSnapshotDoesNotExposeItsMutableInput() {
        var detection = new FaceDetector.Detection(new BoundingBox(0, 0, 1, 1), new Score(1));
        var input = new ArrayList<>(List.of(detection));
        var output = new FaceDetector.Detections(input);
        input.clear();

        assertEquals(List.of(detection), output.detections());
        assertThrows(UnsupportedOperationException.class, () -> output.detections().clear());
    }

    @Test
    void resultValuesRejectMissingRequiredFields() {
        var box = new BoundingBox(0, 0, 1, 1);
        var score = new Score(1);
        assertThrows(NullPointerException.class, () -> new FaceDetector.Detections(null));
        assertThrows(NullPointerException.class,
                () -> new FaceDetector.Detections(Collections.singletonList(null)));
        assertThrows(NullPointerException.class, () -> new FaceDetector.Detection(null, score));
        assertThrows(NullPointerException.class, () -> new FaceDetector.Detection(box, null));
        assertThrows(NullPointerException.class, () -> new LivenessChecker.Assessment(null, score));
        assertThrows(NullPointerException.class,
                () -> new LivenessChecker.Assessment(LivenessChecker.Verdict.INCONCLUSIVE, null));
        assertThrows(NullPointerException.class, () -> new EmotionCandidate.Prediction(null, score));
        assertThrows(NullPointerException.class,
                () -> new EmotionCandidate.Prediction(EmotionCandidate.Expression.NEUTRAL, null));
    }
}
