package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class YoloXDemoIT {
    @Test
    void runsTheExplicitSyntheticEvaluation() throws IOException {
        String model = System.getProperty("dl.yolox.model");
        String output = System.getProperty("dl.yolox.output");
        if (model == null || output == null || model.isBlank() || output.isBlank()) {
            throw new IllegalArgumentException("Set dl.yolox.model and dl.yolox.output");
        }
        YoloXDemo.main(new String[] {model, output});
    }
}
