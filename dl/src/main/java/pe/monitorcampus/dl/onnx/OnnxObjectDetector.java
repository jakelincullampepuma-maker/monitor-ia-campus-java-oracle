package pe.monitorcampus.dl.onnx;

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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.ObjectDetector;
import pe.monitorcampus.dl.RgbImage;

/** YOLOX-S de OpenCV Zoo con una sesión CPU por instancia y carga local explícita. */
public final class OnnxObjectDetector implements ObjectDetector, AutoCloseable {
    public static final String MODEL_SHA256 = "c5c2d13e59ae883e6af3b45daea64af4833a4951c92d116ec270d9ddbe998063";
    public static final int MODEL_BYTES = 35858002;
    private static final String INPUT = "images";
    private static final String OUTPUT = "output";
    private static final Shape INPUT_SHAPE = new Shape(1, 3, YoloXPipeline.INPUT_SIZE, YoloXPipeline.INPUT_SIZE);
    private static final Shape OUTPUT_SHAPE = new Shape(1, YoloXPipeline.ROWS, YoloXPipeline.COLUMNS);

    private final Model model;
    private final Predictor<YoloXPipeline.Prepared, float[]> predictor;
    private final String engineVersion;
    private final double confidenceThreshold;
    private boolean open = true;

    private OnnxObjectDetector(Model model, Predictor<YoloXPipeline.Prepared, float[]> predictor,
                               String engineVersion, double confidenceThreshold) {
        this.model = model;
        this.predictor = predictor;
        this.engineVersion = engineVersion;
        this.confidenceThreshold = confidenceThreshold;
    }

    /** Abre exclusivamente el artefacto fijado de YOLOX-S. */
    public static OnnxObjectDetector open(Path path, double confidenceThreshold) throws IOException {
        if (!(confidenceThreshold > 0 && confidenceThreshold < 1)) {
            throw new IllegalArgumentException("Expected a finite confidence threshold between zero and one");
        }
        byte[] bytes = LocalOnnxFile.readVerified(path, "OpenCV Zoo YOLOX-S", MODEL_BYTES, MODEL_SHA256);
        Engine engine;
        Model model;
        try {
            engine = Engine.getEngine("OnnxRuntime");
            model = engine.newModel("yolox-s-2022nov", Device.cpu());
        } catch (RuntimeException | LinkageError failure) {
            throw new OnnxExecutionException(OnnxExecutionException.Stage.ENGINE_UNAVAILABLE,
                    "Cannot initialize the DJL ONNX Runtime CPU engine", failure);
        }
        try (var input = new ByteArrayInputStream(bytes)) {
            model.load(input, Map.of("intraOpNumThreads", "1", "interOpNumThreads", "1"));
            if (!model.describeInput().keys().equals(List.of(INPUT))) {
                throw new IllegalStateException("Expected the YOLOX input named images");
            }
            String version = engine.getVersion();
            var predictor = model.newPredictor(new YoloXTranslator(), Device.cpu());
            return new OnnxObjectDetector(model, predictor, version, confidenceThreshold);
        } catch (IOException | MalformedModelException | RuntimeException | LinkageError failure) {
            try {
                model.close();
            } catch (RuntimeException | LinkageError closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw new OnnxExecutionException(OnnxExecutionException.Stage.MODEL_LOAD,
                    "Cannot load the verified YOLOX-S model on CPU", failure);
        }
    }

    public synchronized boolean isOpen() {
        return open;
    }

    public String engineVersion() {
        return engineVersion;
    }

    @Override
    public synchronized InferenceResult<Detections> detect(RgbImage image) {
        Objects.requireNonNull(image, "image");
        if (!open) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0);
        }
        long start = System.nanoTime();
        try {
            var prepared = YoloXPipeline.prepare(image);
            var boxes = YoloXPipeline.decode(prepared, predictor.predict(prepared), confidenceThreshold);
            return new InferenceResult.Success<>(new Detections(boxes), System.nanoTime() - start);
        } catch (TranslateException | RuntimeException | LinkageError failure) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.INFERENCE_ERROR,
                    System.nanoTime() - start);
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

    private static final class YoloXTranslator implements Translator<YoloXPipeline.Prepared, float[]> {
        @Override
        public NDList processInput(TranslatorContext context, YoloXPipeline.Prepared image) {
            var array = context.getNDManager().create(image.tensor(), INPUT_SHAPE);
            array.setName(INPUT);
            return new NDList(array);
        }

        @Override
        public float[] processOutput(TranslatorContext context, NDList output) {
            var array = output.singletonOrThrow();
            if (!OUTPUT.equals(array.getName()) || array.getDataType() != DataType.FLOAT32
                    || !OUTPUT_SHAPE.equals(array.getShape())) {
                throw new IllegalStateException("Unexpected YOLOX output. Expected output FLOAT32 [1,8400,85]");
            }
            return array.toFloatArray();
        }

        @Override
        public Batchifier getBatchifier() {
            return null;
        }
    }
}
