package pe.monitorcampus.dl;

import java.util.List;
import java.util.Objects;

/** Localiza objetos autorizados en escenas de ensayo sin personas. */
@FunctionalInterface
public interface ObjectDetector {
    InferenceResult<Detections> detect(RgbImage image);

    record Detections(List<Detection> detections) {
        public Detections {
            detections = List.copyOf(detections);
        }
    }

    record Detection(ObjectCategory category, BoundingBox box, Score confidence) {
        public Detection {
            Objects.requireNonNull(category, "category");
            Objects.requireNonNull(box, "box");
            Objects.requireNonNull(confidence, "confidence");
        }
    }
}
