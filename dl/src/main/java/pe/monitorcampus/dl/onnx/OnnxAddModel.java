package pe.monitorcampus.dl.onnx;

import ai.djl.Device;
import ai.djl.MalformedModelException;
import ai.djl.Model;
import ai.djl.engine.Engine;
import ai.djl.inference.Predictor;
import ai.djl.ndarray.NDArray;
import ai.djl.ndarray.NDList;
import ai.djl.ndarray.types.DataType;
import ai.djl.ndarray.types.Shape;
import ai.djl.translate.Batchifier;
import ai.djl.translate.TranslateException;
import ai.djl.translate.Translator;
import ai.djl.translate.TranslatorContext;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Sesión CPU para el fixture matemático oficial ONNX test_add, fijado por SHA-256. */
public final class OnnxAddModel implements AutoCloseable {
    public static final String ENGINE_NAME = "OnnxRuntime";
    public static final String MODEL_SHA256 = "93cf0438706cddabf683adc8b13c8a17c4b8b12d8bccb1b041268e1f4dff0a2d";
    public static final int MODEL_BYTES = 129;
    public static final int ELEMENT_COUNT = 60;

    private static final Shape SHAPE = new Shape(3, 4, 5);
    private static final String LEFT = "x";
    private static final String RIGHT = "y";
    private static final String OUTPUT = "sum";

    private final Model model;
    private final Predictor<Inputs, float[]> predictor;
    private final String engineVersion;
    private boolean open = true;

    private OnnxAddModel(Model model, Predictor<Inputs, float[]> predictor, String engineVersion) {
        this.model = model;
        this.predictor = predictor;
        this.engineVersion = engineVersion;
    }

    /** Comprueba el registro del proveedor sin crear una sesión ni abrir un modelo. */
    public static boolean isEngineRegistered() {
        return Engine.hasEngine(ENGINE_NAME);
    }

    /** Lee un archivo local, verifica sus bytes y abre explícitamente una sesión CPU. */
    public static OnnxAddModel open(Path path) throws IOException {
        byte[] bytes = readVerified(path);
        Engine engine;
        Model model;
        try {
            engine = Engine.getEngine(ENGINE_NAME);
            model = engine.newModel("test_add", Device.cpu());
        } catch (RuntimeException | LinkageError failure) {
            throw new OnnxExecutionException(OnnxExecutionException.Stage.ENGINE_UNAVAILABLE,
                    "Cannot initialize the DJL ONNX Runtime CPU engine", failure);
        }

        try (var input = new ByteArrayInputStream(bytes)) {
            model.load(input, Map.of("intraOpNumThreads", "1", "interOpNumThreads", "1"));
            var names = model.describeInput().keys();
            if (names.size() != 2 || !new HashSet<>(names).equals(Set.of(LEFT, RIGHT))) {
                throw new IllegalStateException("Expected ONNX inputs x and y");
            }
            var predictor = model.newPredictor(new AddTranslator(), Device.cpu());
            return new OnnxAddModel(model, predictor, engine.getVersion());
        } catch (IOException | MalformedModelException | RuntimeException | LinkageError failure) {
            try {
                model.close();
            } catch (RuntimeException | LinkageError closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw new OnnxExecutionException(OnnxExecutionException.Stage.MODEL_LOAD,
                    "Cannot load the verified test_add model on CPU", failure);
        }
    }

    public String engineVersion() {
        return engineVersion;
    }

    public synchronized boolean isOpen() {
        return open;
    }

    /** Envía dos tensores FLOAT32 [3, 4, 5] a la sesión y devuelve una copia de la salida. */
    public synchronized Output infer(float[] x, float[] y) {
        if (!open) {
            throw new IllegalStateException("ONNX model session is closed");
        }
        Inputs inputs = new Inputs(validInput(x, LEFT), validInput(y, RIGHT));
        long start = System.nanoTime();
        try {
            float[] output = predictor.predict(inputs);
            return new Output(output, System.nanoTime() - start);
        } catch (TranslateException | RuntimeException | LinkageError failure) {
            throw new OnnxExecutionException(OnnxExecutionException.Stage.INFERENCE,
                    "CPU inference failed for test_add", failure);
        }
    }

    @Override
    public synchronized void close() {
        if (!open) {
            return;
        }
        open = false;
        try (model) {
            predictor.close();
        }
    }

    private static byte[] readVerified(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        if (!Files.isRegularFile(path) || !path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".onnx")) {
            throw new IOException("Expected a local regular .onnx file");
        }
        try (var stream = Files.newInputStream(path)) {
            byte[] bytes = stream.readNBytes(MODEL_BYTES + 1);
            if (bytes.length != MODEL_BYTES || !MODEL_SHA256.equals(sha256(bytes))) {
                throw new IOException("Invalid size or SHA-256 for the test_add model");
            }
            return bytes;
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by Java", impossible);
        }
    }

    private static float[] validInput(float[] input, String name) {
        Objects.requireNonNull(input, name);
        if (input.length != ELEMENT_COUNT) {
            throw new IllegalArgumentException(name + " must have 60 elements for shape [3, 4, 5]");
        }
        float[] copy = input.clone();
        for (float value : copy) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(name + " contains a non-finite number");
            }
        }
        return copy;
    }

    /** Tensor FLOAT32 de salida, aplanado por filas, y latencia del predictor en nanosegundos. */
    public record Output(float[] values, long latencyNanos) {
        public Output {
            Objects.requireNonNull(values, "values");
            if (values.length != ELEMENT_COUNT || latencyNanos < 0) {
                throw new IllegalArgumentException("Expected 60 outputs and a non-negative latency");
            }
            values = values.clone();
        }

        @Override
        public float[] values() {
            return values.clone();
        }
    }

    private record Inputs(float[] x, float[] y) {}

    private static final class AddTranslator implements Translator<Inputs, float[]> {
        @Override
        public NDList processInput(TranslatorContext context, Inputs input) {
            var manager = context.getNDManager();
            NDArray x = manager.create(input.x(), SHAPE);
            NDArray y = manager.create(input.y(), SHAPE);
            x.setName(LEFT);
            y.setName(RIGHT);
            return new NDList(x, y);
        }

        @Override
        public float[] processOutput(TranslatorContext context, NDList outputs) {
            NDArray sum = outputs.singletonOrThrow();
            if (!OUTPUT.equals(sum.getName()) || !SHAPE.equals(sum.getShape()) || sum.getDataType() != DataType.FLOAT32) {
                throw new IllegalStateException("Expected sum as a FLOAT32 tensor of shape [3, 4, 5]");
            }
            float[] values = sum.toFloatArray();
            for (float value : values) {
                if (!Float.isFinite(value)) {
                    throw new ArithmeticException("ONNX Runtime returned a non-finite sum");
                }
            }
            return values;
        }

        @Override
        public Batchifier getBatchifier() {
            return null;
        }
    }
}
