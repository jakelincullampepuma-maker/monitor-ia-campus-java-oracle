package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnnxObjectDetectorTest {
    @TempDir
    Path temp;

    @Test
    void rejectsMissingModelAndInvalidThresholdBeforeInitializingAnEngine() {
        Path missing = temp.resolve("missing.onnx");
        assertThrows(IllegalArgumentException.class, () -> OnnxObjectDetector.open(missing, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> OnnxObjectDetector.open(missing, 1));
        assertThrows(NullPointerException.class, () -> OnnxObjectDetector.open(null, 0.5));
        assertTrue(assertThrows(IOException.class, () -> OnnxObjectDetector.open(missing, 0.5))
                .getMessage().contains("regular .onnx"));
    }

    @Test
    void rejectsCorruptModelEvenWithTheExpectedSize() throws IOException {
        Path corrupt = temp.resolve("corrupt.onnx");
        try (var data = new RandomAccessFile(corrupt.toFile(), "rw")) {
            data.setLength(OnnxObjectDetector.MODEL_BYTES);
        }
        assertTrue(assertThrows(IOException.class, () -> OnnxObjectDetector.open(corrupt, 0.5))
                .getMessage().contains("SHA-256"));
    }
}
