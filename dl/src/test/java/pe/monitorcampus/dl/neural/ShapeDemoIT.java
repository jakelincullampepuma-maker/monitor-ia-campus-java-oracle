package pe.monitorcampus.dl.neural;

import org.junit.jupiter.api.Test;

class ShapeDemoIT {
    @Test
    void runsTheExplicitFigureExperiment() throws Exception {
        ShapeDemo.main(new String[] {System.getProperty("dl.shapes.output"), System.getProperty("dl.shapes.onnx")});
    }
}
