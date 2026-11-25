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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import pe.monitorcampus.dl.FaceDetector;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.SyntheticImage;

/** Detector YuNet de representaciones faciales sintéticas con una sesión CPU explícita. */
public final class OnnxFaceDetector implements FaceDetector, AutoCloseable {
    public static final String MODEL_SHA256 = "8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4";
    public static final int MODEL_BYTES = 232589;
    private static final String INPUT = "input";
    private static final String ENGINE = "OnnxRuntime";
    private static final Shape INPUT_SHAPE = new Shape(1, 3, YuNetPipeline.INPUT_SIZE, YuNetPipeline.INPUT_SIZE);

    private final Model model;
    private final Predictor<YuNetPipeline.Prepared, List<YuNetPipeline.Candidate>> predictor;
    private final String engineVersion;
    private boolean open = true;

    private OnnxFaceDetector(Model model, Predictor<YuNetPipeline.Prepared, List<YuNetPipeline.Candidate>> predictor,
                             String engineVersion) {
        this.model = model;
        this.predictor = predictor;
        this.engineVersion = engineVersion;
    }

    /** Verifica el artefacto local y carga YuNet explícitamente. El perfil onnx-cpu aporta el motor. */
    public static OnnxFaceDetector open(Path path) throws IOException {
        byte[] bytes = LocalOnnxFile.readVerified(path, "YuNet 2023mar", MODEL_BYTES, MODEL_SHA256);
        Engine engine;
        Model model;
        try {
            engine = Engine.getEngine(ENGINE);
            model = engine.newModel("yunet-2023mar", Device.cpu());
        } catch (RuntimeException | LinkageError failure) {
            throw new OnnxExecutionException(OnnxExecutionException.Stage.ENGINE_UNAVAILABLE,
                    "Cannot initialize the DJL ONNX Runtime CPU engine", failure);
        }
        try (var stream = new ByteArrayInputStream(bytes)) {
            model.load(stream, Map.of("intraOpNumThreads", "1", "interOpNumThreads", "1"));
            if (!model.describeInput().keys().equals(List.of(INPUT))) {
                throw new IllegalStateException("Expected the YuNet input named input");
            }
            String version = engine.getVersion();
            var predictor = model.newPredictor(new YuNetTranslator(), Device.cpu());
            return new OnnxFaceDetector(model, predictor, version);
        } catch (IOException | MalformedModelException | RuntimeException | LinkageError failure) {
            try {
                model.close();
            } catch (RuntimeException | LinkageError closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw new OnnxExecutionException(OnnxExecutionException.Stage.MODEL_LOAD,
                    "Cannot load the verified YuNet model on CPU", failure);
        }
    }

    public String engineVersion() {
        return engineVersion;
    }

    public synchronized boolean isOpen() {
        return open;
    }

    /** La latencia incluye preprocesamiento, inferencia y posprocesamiento. */
    @Override
    public synchronized InferenceResult<Detections> detect(SyntheticImage image) {
        Objects.requireNonNull(image, "image");
        if (!open) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0);
        }
        long start = System.nanoTime();
        try {
            var prepared = YuNetPipeline.prepare(image);
            var detections = YuNetPipeline.finish(prepared, predictor.predict(prepared));
            return new InferenceResult.Success<>(new Detections(detections), System.nanoTime() - start);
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

    private static final class YuNetTranslator
            implements Translator<YuNetPipeline.Prepared, List<YuNetPipeline.Candidate>> {
        @Override
        public NDList processInput(TranslatorContext ctx, YuNetPipeline.Prepared image) {
            var input = ctx.getNDManager().create(image.tensor(), INPUT_SHAPE);
            input.setName(INPUT);
            return new NDList(input);
        }

        @Override
        public List<YuNetPipeline.Candidate> processOutput(TranslatorContext ctx, NDList output) {
            List<YuNetPipeline.Candidate> candidates = new ArrayList<>();
            for (int stride : new int[] {8, 16, 32}) {
                int grid = YuNetPipeline.INPUT_SIZE / stride;
                int cells = grid * grid;
                YuNetPipeline.decodeScale(candidates, stride,
                        tensor(output, "cls_" + stride, cells, 1),
                        tensor(output, "obj_" + stride, cells, 1),
                        tensor(output, "bbox_" + stride, cells, 4));
            }
            return candidates;
        }

        private static float[] tensor(NDList outputs, String name, int cells, int columns) {
            var array = outputs.get(name);
            if (array == null || array.getDataType() != DataType.FLOAT32
                    || !array.getShape().equals(new Shape(1, cells, columns))) {
                throw new IllegalStateException("Unexpected YuNet output " + name);
            }
            return array.toFloatArray();
        }

        @Override
        public Batchifier getBatchifier() {
            return null;
        }
    }
}
