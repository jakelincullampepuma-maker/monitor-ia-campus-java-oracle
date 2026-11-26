package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnnxFaceDetectorTest {
    @TempDir
    Path temp;

    @Test
    void rejectsNullAndMissingArtifactsBeforeEngineInitialization() {
        assertThrows(NullPointerException.class, () -> OnnxFaceDetector.open(null));
        assertTrue(assertThrows(IOException.class, () -> OnnxFaceDetector.open(temp.resolve("missing.onnx")))
                .getMessage().contains("regular .onnx"));
    }

    @Test
    void rejectsCorruptionEvenWhenTheLengthMatches() throws IOException {
        Path file = Files.write(temp.resolve("corrupt.onnx"), new byte[OnnxFaceDetector.MODEL_BYTES]);
        assertTrue(assertThrows(IOException.class, () -> OnnxFaceDetector.open(file))
                .getMessage().contains("SHA-256"));
    }
}
