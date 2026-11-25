package pe.monitorcampus.dl;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.dl.InferenceResult.FailureReason.INFERENCE_ERROR;
import static pe.monitorcampus.dl.InferenceResult.FailureReason.UNAVAILABLE;

/** Dobles sintéticos para comprobar las firmas y los resultados de los contratos. */
class InferenceContractsTest {
    private final SyntheticImage sample = new SyntheticImage(2, 2, new byte[] {0, 1, 1, 0});

    @Test
    void simulatedDetectorReturnsAnInBoundsDetectionAndLatency() {
        var detection = new FaceDetector.Detection(new BoundingBox(0, 1, 2, 1), new Score(0.75));
        FaceDetector simulated = image -> {
            assertTrue(detection.box().fitsWithin(image));
            return new InferenceResult.Success<>(new FaceDetector.Detections(List.of(detection)), 12);
        };

        assertEquals(new InferenceResult.Success<>(new FaceDetector.Detections(List.of(detection)), 12),
                simulated.detect(sample));
    }

    @Test
    void simulatedDetectorDistinguishesEmptyUnavailableAndInferenceError() {
        FaceDetector empty = image -> new InferenceResult.Success<>(new FaceDetector.Detections(List.of()), 8);
        FaceDetector unavailable = image -> new InferenceResult.Failure<>(UNAVAILABLE, 0);
        FaceDetector failed = image -> new InferenceResult.Failure<>(INFERENCE_ERROR, 7);

        assertEquals(new InferenceResult.Success<>(new FaceDetector.Detections(List.of()), 8), empty.detect(sample));
        assertEquals(new InferenceResult.Failure<>(UNAVAILABLE, 0), unavailable.detect(sample));
        assertEquals(new InferenceResult.Failure<>(INFERENCE_ERROR, 7), failed.detect(sample));
    }

    @Test
    void simulatedMatcherReturnsSimilarityOrAnEmptyComparison() {
        IdentityMatcher simulated = (reference, input) -> {
            Objects.requireNonNull(reference);
            Objects.requireNonNull(input);
            Optional<Score> score = reference.width() == input.width()
                    ? Optional.of(new Score(0.8)) : Optional.empty();
            return new InferenceResult.Success<>(score, 14);
        };
        var other = new SyntheticImage(1, 2, new byte[2]);

        assertEquals(new InferenceResult.Success<>(Optional.of(new Score(0.8)), 14),
                simulated.compare(sample, sample));
        assertEquals(new InferenceResult.Success<>(Optional.empty(), 14), simulated.compare(sample, other));
        assertThrows(NullPointerException.class, () -> simulated.compare(null, sample));
        assertThrows(NullPointerException.class, () -> simulated.compare(sample, null));
    }

    @Test
    void simulatedLivenessCanReturnAnInconclusiveAssessment() {
        var assessment = new LivenessChecker.Assessment(LivenessChecker.Verdict.INCONCLUSIVE, new Score(0.4));
        LivenessChecker simulated = image -> new InferenceResult.Success<>(assessment, 3);

        assertEquals(new InferenceResult.Success<>(assessment, 3), simulated.check(sample));
    }

    @Test
    void simulatedExpressionCandidateCanLabelOrAbstain() {
        var prediction = new EmotionCandidate.Prediction(EmotionCandidate.Expression.SMILE, new Score(0.9));
        EmotionCandidate simulated = image -> new InferenceResult.Success<>(Optional.of(prediction), 6);
        EmotionCandidate abstaining = image -> new InferenceResult.Success<>(Optional.empty(), 2);

        assertEquals(new InferenceResult.Success<>(Optional.of(prediction), 6), simulated.evaluate(sample));
        assertEquals(new InferenceResult.Success<>(Optional.empty(), 2), abstaining.evaluate(sample));
    }
}
