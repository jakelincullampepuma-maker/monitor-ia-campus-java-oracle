package pe.monitorcampus.dl.onnx;

import java.util.List;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.ObjectDetector.Detection;
import pe.monitorcampus.dl.Score;
import pe.monitorcampus.dl.onnx.ObjectEvaluation.Reference;
import pe.monitorcampus.dl.onnx.ObjectEvaluation.Status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static pe.monitorcampus.dl.ObjectCategory.BOTTLE;
import static pe.monitorcampus.dl.ObjectCategory.CUP;

class ObjectEvaluationTest {
    @Test
    void matchesOneToOneByClassAndKeepsDuplicatesAndMisses() {
        var box = new BoundingBox(0, 0, 10, 10);
        var refs = List.of(new Reference(BOTTLE, box), new Reference(CUP, new BoundingBox(50, 50, 10, 10)));
        var low = new Detection(BOTTLE, box, new Score(0.7));
        var high = new Detection(BOTTLE, box, new Score(0.9));
        var wrongClass = new Detection(CUP, box, new Score(0.8));
        var events = ObjectEvaluation.match(refs, List.of(low, wrongClass, high));
        assertEquals(List.of(Status.TP, Status.FP, Status.FP, Status.FN),
                events.stream().map(ObjectEvaluation.Event::status).toList());
        assertEquals(high, events.getFirst().prediction());
        var metrics = ObjectEvaluation.summarize(events);
        assertEquals(1.0 / 3, metrics.precision());
        assertEquals(0.5, metrics.recall());
        assertEquals(0.4, metrics.f1());
        assertEquals(1.0, metrics.meanMatchedIou());
    }

    @Test
    void leavesZeroDenominatorsUndefinedAndRejectsInsufficientOverlap() {
        var box = new BoundingBox(0, 0, 10, 10);
        var reference = new Reference(CUP, box);
        var lowIou = new Detection(CUP, new BoundingBox(6, 0, 10, 10), new Score(1));
        var events = ObjectEvaluation.match(List.of(reference), List.of(lowIou));
        assertEquals(Status.FP, events.getFirst().status());
        assertEquals(0.25, events.getFirst().iou());
        var empty = ObjectEvaluation.summarize(List.of());
        assertTrue(Double.isNaN(empty.precision()));
        assertTrue(Double.isNaN(empty.recall()));
        assertTrue(Double.isNaN(empty.f1()));
        assertTrue(Double.isNaN(empty.meanMatchedIou()));
    }
}
