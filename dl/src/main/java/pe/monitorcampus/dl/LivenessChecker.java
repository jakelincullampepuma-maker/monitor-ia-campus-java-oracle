package pe.monitorcampus.dl;

import java.util.Objects;

/** Evalúa señales simuladas de prueba de vida en una imagen sintética. */
@FunctionalInterface
public interface LivenessChecker {
    /** Requiere una muestra no nula. Una evaluación inconclusa puede ser exitosa. */
    InferenceResult<Assessment> check(SyntheticImage sample);

    /** La confianza indica el respaldo experimental del veredicto, incluida la abstención. */
    record Assessment(Verdict verdict, Score confidence) {
        public Assessment {
            Objects.requireNonNull(verdict, "verdict");
            Objects.requireNonNull(confidence, "confidence");
        }
    }

    enum Verdict {
        SIGNAL_PRESENT,
        SIGNAL_ABSENT,
        INCONCLUSIVE
    }
}
