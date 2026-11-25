package pe.monitorcampus.dl;

import java.util.Objects;
import java.util.Optional;

/** Clasifica expresiones visibles en representaciones faciales sintéticas. */
@FunctionalInterface
public interface EmotionCandidate {
    /** Requiere una muestra no nula. Un éxito vacío representa una abstención. */
    InferenceResult<Optional<Prediction>> evaluate(SyntheticImage sample);

    /** Una confianza mayor indica más respaldo experimental para la etiqueta visible. */
    record Prediction(Expression expression, Score confidence) {
        public Prediction {
            Objects.requireNonNull(expression, "expression");
            Objects.requireNonNull(confidence, "confidence");
        }
    }

    enum Expression {
        SMILE,
        FROWN,
        NEUTRAL
    }
}
