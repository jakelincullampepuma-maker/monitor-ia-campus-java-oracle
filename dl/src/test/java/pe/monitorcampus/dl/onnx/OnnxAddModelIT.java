package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Integración nativa. Requiere el perfil onnx-cpu y un archivo local fijado por SHA-256. */
class OnnxAddModelIT {
    private static Path modelPath;

    @BeforeAll
    static void requireLocalFixture() {
        String localFile = System.getProperty("dl.onnx.model");
        if (localFile == null || localFile.isBlank()) {
            fail("Set -Ddl.onnx.model to the verified local test_add file");
        }
        assertTrue(OnnxAddModel.isEngineRegistered(), "Enable the onnx-cpu Maven profile");
        modelPath = Path.of(localFile);
    }

    @Test
    void loadsRealCpuEngineAndChecksEveryElement() throws IOException {
        float[] x = new float[OnnxAddModel.ELEMENT_COUNT];
        float[] y = new float[x.length];
        float[] expected = new float[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i] = i;
            y[i] = 0.5f * i - 10;
            expected[i] = 1.5f * i - 10;
        }
        try (var model = OnnxAddModel.open(modelPath)) {
            assertTrue(model.isOpen());
            assertEquals("1.21.1", model.engineVersion());
            var result = model.infer(x, y);
            assertArrayEquals(expected, result.values(), 1e-6f);
            assertTrue(result.latencyNanos() >= 0);
        }
    }

    @Test
    void rejectsInvalidDimensionsAndNonFiniteInputs() throws IOException {
        float[] valid = filled(1f);
        try (var model = OnnxAddModel.open(modelPath)) {
            assertThrows(IllegalArgumentException.class, () -> model.infer(new float[59], valid));
            assertThrows(IllegalArgumentException.class, () -> model.infer(valid, new float[61]));
            assertThrows(IllegalArgumentException.class, () -> model.infer(filled(Float.NaN), valid));
            assertThrows(IllegalArgumentException.class, () -> model.infer(valid, filled(Float.POSITIVE_INFINITY)));
            assertThrows(NullPointerException.class, () -> model.infer(null, valid));
            assertArrayEquals(filled(2f), model.infer(valid, valid).values(), 0f);
        }
    }

    @Test
    void reportsNativeOverflowAndKeepsTheSessionUsable() throws IOException {
        float[] maximum = filled(Float.MAX_VALUE);
        try (var model = OnnxAddModel.open(modelPath)) {
            var error = assertThrows(OnnxExecutionException.class, () -> model.infer(maximum, maximum));
            assertEquals(OnnxExecutionException.Stage.INFERENCE, error.stage());
            assertArrayEquals(filled(3f), model.infer(filled(1f), filled(2f)).values(), 0f);
        }
    }

    @Test
    void runsRepeatedlyClosesIdempotentlyAndReopens() throws IOException {
        var original = OnnxAddModel.open(modelPath);
        try (original) {
            for (int i = 0; i < 20; i++) {
                assertArrayEquals(filled(i + 1f), original.infer(filled(i), filled(1f)).values(), 0f);
            }
        }
        original.close();
        assertFalse(original.isOpen());
        assertThrows(IllegalStateException.class, () -> original.infer(filled(1f), filled(1f)));

        try (var reopened = OnnxAddModel.open(modelPath)) {
            assertTrue(reopened.isOpen());
            assertArrayEquals(filled(-2f), reopened.infer(filled(-3f), filled(1f)).values(), 0f);
        }
    }

    private static float[] filled(float value) {
        float[] array = new float[OnnxAddModel.ELEMENT_COUNT];
        Arrays.fill(array, value);
        return array;
    }
}
