package pe.monitorcampus.dl.neural;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.neural.ShapeOnnxSession.Scores;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ShapeOnnxIT {
    @Test
    void verifiesNativeParityOnTheFullSyntheticValidationPartition() throws IOException {
        var network = ShapeNetwork.train().network();
        try (var model = ShapeOnnxSession.open(network)) {
            for (var sample : ShapeCorpus.create(ShapeCorpus.Split.VALIDATION)) {
                var input = ShapeNetwork.features(sample.image());
                assertArrayEquals(network.predict(input), value(model.predict(input)).values(), 1e-5f);
            }
        }
    }

    @Test
    void closesAndReopensWithoutChangingScores() throws IOException {
        var network = ShapeNetwork.train().network();
        var input = ShapeNetwork.features(ShapeCorpus.create(ShapeCorpus.Split.VALIDATION).getFirst().image());
        var model = ShapeOnnxSession.open(network);
        Scores first;
        try (model) {
            first = value(model.predict(input));
        }
        model.close();
        assertEquals(new InferenceResult.Failure<Scores>(InferenceResult.FailureReason.UNAVAILABLE, 0), model.predict(input));
        try (var reopened = ShapeOnnxSession.open(network)) {
            assertEquals(first, value(reopened.predict(input)));
        }
    }

    private static Scores value(InferenceResult<Scores> result) {
        assertInstanceOf(InferenceResult.Success.class, result);
        return ((InferenceResult.Success<Scores>) result).value();
    }
}
