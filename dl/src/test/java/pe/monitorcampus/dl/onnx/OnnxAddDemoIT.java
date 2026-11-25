package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import org.junit.jupiter.api.Test;

/** Punto de entrada explícito a la demo, mediante el classpath que construye el reactor Maven. */
class OnnxAddDemoIT {
    @Test
    void runsDemoInAFreshJvm() throws IOException {
        OnnxAddDemo.main(new String[] {System.getProperty("dl.onnx.model", "")});
    }
}
