package pe.monitorcampus.dl;

import java.util.Optional;

/** Compara dos muestras sintéticas en un experimento de similitud. */
@FunctionalInterface
public interface IdentityMatcher {
    /**
     * Requiere muestras no nulas. Una puntuación mayor indica mayor similitud experimental.
     * Un resultado exitoso vacío indica que no se pudo obtener una comparación válida.
     */
    InferenceResult<Optional<Score>> compare(SyntheticImage reference, SyntheticImage sample);
}
