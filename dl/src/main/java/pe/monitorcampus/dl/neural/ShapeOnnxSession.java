package pe.monitorcampus.dl.neural;

import ai.djl.Device;
import ai.djl.MalformedModelException;
import ai.djl.Model;
import ai.djl.engine.Engine;
import ai.djl.inference.Predictor;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.types.DataType;
import ai.djl.ndarray.types.Shape;
import ai.djl.translate.Batchifier;
import ai.djl.translate.TranslateException;
import ai.djl.translate.Translator;
import ai.djl.translate.TranslatorContext;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.onnx.LocalOnnxFile;

/** Inferencia via DJL ONNX Runtime, con exportación local de un modelo entrenado en Java. */
public final class ShapeOnnxSession implements AutoCloseable {
    private final Model model;
    private final Predictor<float[], Scores> predictor;
    private boolean open = true;

    public record Scores(float circle, float triangle, float square) {
        public Scores {
            for (float score : new float[] {circle, triangle, square}) {
                if (!(score >= 0 && score <= 1)) {
                    throw new IllegalArgumentException("Invalid ONNX score");
                }
            }
        }

        public float[] values() {
            return new float[] {circle, triangle, square};
        }

        public ShapeNetwork.Figure predictedFigure() {
            return ShapeNetwork.Figure.values()[ShapeNetwork.best(values())];
        }
    }

    private ShapeOnnxSession(Model model, Predictor<float[], Scores> predictor) {
        this.model = model;
        this.predictor = predictor;
    }

    public static ShapeOnnxSession open(ShapeNetwork network) throws IOException {
        return openBytes(Objects.requireNonNull(network, "network").toOnnx());
    }

    /** Abre los pesos exportados en D6. La carga no ejecuta entrenamiento. */
    public static ShapeOnnxSession openFile(Path path) throws IOException {
        return openBytes(LocalOnnxFile.readVerified(path, "D6 figures", 9759,
                "875c411a2564319378734c813591d6497a7bb617b9557400930d820f47eac92f"));
    }

    private static ShapeOnnxSession openBytes(byte[] bytes) throws IOException {
        Model model;
        try {
            model = Engine.getEngine("OnnxRuntime").newModel("synthetic-shapes", Device.cpu());
        } catch (RuntimeException | LinkageError failure) {
            throw new IOException("Expected the onnx-cpu profile and CPU runtime", failure);
        }
        try (var stream = new ByteArrayInputStream(bytes)) {
            model.load(stream, Map.of("intraOpNumThreads", "1", "interOpNumThreads", "1"));
            return new ShapeOnnxSession(model, model.newPredictor(new ScoringTranslator(), Device.cpu()));
        } catch (IOException | MalformedModelException | RuntimeException | LinkageError failure) {
            try {
                model.close();
            } catch (RuntimeException | LinkageError closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw new IOException("Cannot open generated figure model", failure);
        }
    }

    public synchronized InferenceResult<Scores> predict(float[] features) {
        if (!open) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0);
        }
        ShapeNetwork.validate(features);
        long start = System.nanoTime();
        try {
            return new InferenceResult.Success<>(predictor.predict(features.clone()), System.nanoTime() - start);
        } catch (TranslateException | RuntimeException | LinkageError failure) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.INFERENCE_ERROR, System.nanoTime() - start);
        }
    }

    @Override
    public synchronized void close() {
        if (open) {
            open = false;
            try (model) {
                predictor.close();
            }
        }
    }

    private static final class ScoringTranslator implements Translator<float[], Scores> {
        @Override
        public NDList processInput(TranslatorContext context, float[] input) {
            var tensor = context.getNDManager().create(input, new Shape(1, ShapeNetwork.INPUT));
            tensor.setName("raster");
            return new NDList(tensor);
        }

        @Override
        public Scores processOutput(TranslatorContext context, NDList output) {
            var tensor = output.singletonOrThrow();
            if (!"scores".equals(tensor.getName()) || tensor.getDataType() != DataType.FLOAT32
                    || !tensor.getShape().equals(new Shape(1, ShapeNetwork.OUTPUT))) {
                throw new IllegalStateException("Expected scores FLOAT32 [1,3]");
            }
            float[] scores = tensor.toFloatArray();
            return new Scores(scores[0], scores[1], scores[2]);
        }

        @Override
        public Batchifier getBatchifier() {
            return null;
        }
    }
}
