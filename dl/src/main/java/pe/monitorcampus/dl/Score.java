package pe.monitorcampus.dl;

/** Puntuación finita en [0, 1]. Cada contrato define qué significa su puntuación. */
public record Score(double value) {
    public Score {
        if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
            throw new IllegalArgumentException("Score must be finite and in [0, 1]");
        }
    }
}
