package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class FaceDetectionDemoIT {
    @Test
    void runsTheExplicitDemo() throws IOException {
        String model = System.getProperty("dl.yunet.model");
        String output = System.getProperty("dl.yunet.output");
        if (model == null || output == null || model.isBlank() || output.isBlank()) {
            throw new IllegalArgumentException("Set dl.yunet.model and dl.yunet.output");
        }
        FaceDetectionDemo.main(new String[] {model, output});
    }
}
