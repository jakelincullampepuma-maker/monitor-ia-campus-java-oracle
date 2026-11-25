package pe.monitorcampus.dl.onnx;

/** Fallo del motor experimental. El motivo identifica la etapa que falló. */
public final class OnnxExecutionException extends RuntimeException {
    public enum Stage {
        ENGINE_UNAVAILABLE,
        MODEL_LOAD,
        INFERENCE
    }

    private final Stage stage;

    OnnxExecutionException(Stage stage, String message, Throwable cause) {
        super(message, cause);
        this.stage = stage;
    }

    public Stage stage() {
        return stage;
    }
}
