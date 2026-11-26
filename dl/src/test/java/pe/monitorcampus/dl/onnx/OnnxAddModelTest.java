package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Validaciones que no necesitan proveedor nativo ni fixture externo. */
class OnnxAddModelTest {
    @TempDir
    Path temp;

    @Test
    void rejectsMissingPathAndDirectoriesBeforeInitializingTheEngine() {
        var missing = assertThrows(IOException.class, () -> OnnxAddModel.open(temp.resolve("missing.onnx")));
        var directory = assertThrows(IOException.class, () -> OnnxAddModel.open(temp));
        assertTrue(missing.getMessage().contains("regular .onnx"));
        assertTrue(directory.getMessage().contains("regular .onnx"));
        assertThrows(NullPointerException.class, () -> OnnxAddModel.open(null));
    }

    @Test
    void rejectsWrongExtensionEmptyFilesAndCorruptionOfExpectedSize() throws IOException {
        Path text = Files.write(temp.resolve("fixture.txt"), new byte[OnnxAddModel.MODEL_BYTES]);
        Path empty = Files.createFile(temp.resolve("empty.onnx"));
        Path corrupted = Files.write(temp.resolve("corrupted.onnx"), new byte[OnnxAddModel.MODEL_BYTES]);
        Path oversized = Files.write(temp.resolve("oversized.onnx"), new byte[OnnxAddModel.MODEL_BYTES + 1]);
        assertTrue(assertThrows(IOException.class, () -> OnnxAddModel.open(text)).getMessage().contains("regular .onnx"));
        for (Path invalid : new Path[] {empty, corrupted, oversized}) {
            assertTrue(assertThrows(IOException.class, () -> OnnxAddModel.open(invalid))
                    .getMessage().contains("size or SHA-256"));
        }
    }

    @Test
    void outputDefensivelyCopiesAndRequiresTheFixtureShapeAndNonNegativeLatency() {
        float[] original = new float[OnnxAddModel.ELEMENT_COUNT];
        original[0] = 2f;
        var output = new OnnxAddModel.Output(original, 17);
        original[0] = 3f;
        output.values()[0] = 4f;

        assertEquals(2f, output.values()[0]);
        assertEquals(17, output.latencyNanos());
        assertThrows(NullPointerException.class, () -> new OnnxAddModel.Output(null, 0));
        assertThrows(IllegalArgumentException.class, () -> new OnnxAddModel.Output(new float[1], 0));
        assertThrows(IllegalArgumentException.class, () -> new OnnxAddModel.Output(original, -1));
    }
}
