package pe.monitorcampus.dl.onnx;

import java.awt.image.BufferedImage;
import java.util.List;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.ObjectDetector;
import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.SyntheticImage;

/** Entradas fijas y procedurales para la demostración local. */
public final class VisionLabSamples {
    private VisionLabSamples() {}

    public static SyntheticImage face() {
        return SyntheticFaces.raster(SyntheticFaces.firstScene().image());
    }

    public static RgbImage objects() {
        return SyntheticObjects.firstTestScene().rgb();
    }

    public record FaceSample(String id, BufferedImage image, List<BoundingBox> references) {
        public SyntheticImage input() {
            return SyntheticFaces.raster(image);
        }
    }

    public static final class ObjectSample {
        private final SyntheticObjects.Scene scene;

        private ObjectSample(SyntheticObjects.Scene scene) {
            this.scene = scene;
        }

        public String id() {
            return scene.name();
        }

        public BufferedImage image() {
            return scene.image();
        }

        public RgbImage input() {
            return scene.rgb();
        }

        public ObjectCounts evaluate(ObjectDetector.Detections detections) {
            var metrics = ObjectEvaluation.summarize(ObjectEvaluation.match(scene.labels(), detections.detections()));
            return new ObjectCounts(metrics.tp(), metrics.fp(), metrics.fn());
        }
    }

    public record ObjectCounts(int truePositives, int falsePositives, int falseNegatives) {}

    public static List<FaceSample> faces() {
        return SyntheticFaces.scenes().stream()
                .map(scene -> new FaceSample(scene.name(), scene.image(), scene.reference())).toList();
    }

    public static List<ObjectSample> objectScenes() {
        return SyntheticObjects.test().stream().map(ObjectSample::new).toList();
    }
}
