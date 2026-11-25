package pe.monitorcampus.dl;

import java.util.List;
import java.util.Objects;

/** Localiza rostros representados en imágenes sintéticas. */
@FunctionalInterface
public interface FaceDetector {
    /** Requiere una imagen no nula. Las cajas devueltas deben quedar dentro de la imagen. */
    InferenceResult<Detections> detect(SyntheticImage image);

    /** Una lista vacía representa una ejecución exitosa sin detecciones. */
    record Detections(List<Detection> detections) {
        public Detections {
            detections = List.copyOf(detections);
        }
    }

    /** Una confianza mayor indica más respaldo experimental para la detección. */
    record Detection(BoundingBox box, Score confidence) {
        public Detection {
            Objects.requireNonNull(box, "box");
            Objects.requireNonNull(confidence, "confidence");
        }
    }
}
