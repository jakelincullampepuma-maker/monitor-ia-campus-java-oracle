package pe.monitorcampus.dl;

import java.util.Objects;

/** Resultado de una invocación. La latencia mide el procesamiento local en nanosegundos. */
public sealed interface InferenceResult<T> permits InferenceResult.Success, InferenceResult.Failure {
    long latencyNanos();

    /** El contrato específico determina cómo representar un resultado exitoso sin hallazgos. */
    record Success<T>(T value, long latencyNanos) implements InferenceResult<T> {
        public Success {
            Objects.requireNonNull(value, "value");
            validateLatency(latencyNanos);
        }
    }

    record Failure<T>(FailureReason reason, long latencyNanos) implements InferenceResult<T> {
        public Failure {
            Objects.requireNonNull(reason, "reason");
            validateLatency(latencyNanos);
        }
    }

    enum FailureReason {
        /** La implementación carece de los recursos necesarios para procesar la solicitud. */
        UNAVAILABLE,
        /** La implementación intentó procesar la solicitud y no pudo completarla. */
        INFERENCE_ERROR
    }

    private static void validateLatency(long latencyNanos) {
        if (latencyNanos < 0) {
            throw new IllegalArgumentException("Latency in nanoseconds must not be negative");
        }
    }
}
