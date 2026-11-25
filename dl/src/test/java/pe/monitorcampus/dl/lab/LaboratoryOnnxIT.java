package pe.monitorcampus.dl.lab;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.ObjectCategory;
import pe.monitorcampus.dl.ObjectDetector;
import pe.monitorcampus.dl.neural.ShapeNetwork;
import pe.monitorcampus.dl.neural.ShapeOnnxSession;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

class LaboratoryOnnxIT {
    @TempDir
    Path temp;

    @Test
    void runsAllThreeOnnxComponentsThroughTheFacade() {
        try (var lab = new SyntheticLaboratory()) {
            assertEquals(State.READY, lab.openYuNet(model("dl.yunet.model")).state());
            assertInstanceOf(InferenceResult.Success.class, lab.detectFaces());
            assertEquals(State.CLOSED, lab.unload(Component.YUNET).state());
            assertEquals(State.READY, lab.openYoloX(model("dl.yolox.model"), 0.50).state());
            var objects = assertInstanceOf(InferenceResult.Success.class, lab.detectObjects());
            assertTrue(assertInstanceOf(ObjectDetector.Detections.class, objects.value()).detections().stream()
                    .anyMatch(detection -> detection.category() == ObjectCategory.BOTTLE));
            assertEquals(State.CLOSED, lab.unload(Component.YOLOX_S).state());
            assertEquals(State.READY, lab.openFigures(model("dl.lab.figures")).state());
            var figure = assertInstanceOf(InferenceResult.Success.class, lab.classifyFigure());
            assertEquals(ShapeNetwork.Figure.CIRCULO,
                    assertInstanceOf(ShapeOnnxSession.Scores.class, figure.value()).predictedFigure());
        }
    }

    @Test
    void rejectsWrongModelBytesAndAllowsRetry() throws Exception {
        try (var lab = new SyntheticLaboratory()) {
            var corrupt = Files.writeString(temp.resolve("corrupt.onnx"), "invalid");
            assertEquals(Issue.INVALID_RESOURCE, lab.openYuNet(corrupt).issue());
            assertEquals(Issue.INVALID_RESOURCE, lab.openFigures(corrupt).issue());
            assertEquals(State.READY, lab.openYuNet(model("dl.yunet.model")).state());
        }
    }

    private static Path model(String property) {
        return Path.of(System.getProperty(property));
    }
}
