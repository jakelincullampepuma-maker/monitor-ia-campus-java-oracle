package pe.monitorcampus.dl.lab;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import pe.monitorcampus.application.ModelAvailability;
import pe.monitorcampus.dl.EmotionCandidate;
import pe.monitorcampus.dl.FaceDetector;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.ObjectDetector;
import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.SyntheticImage;
import pe.monitorcampus.dl.emoscan.EmoScanClassifier;
import pe.monitorcampus.dl.neural.ShapeNetwork;
import pe.monitorcampus.dl.neural.ShapeOnnxSession;
import pe.monitorcampus.dl.onnx.OnnxAddModel;
import pe.monitorcampus.dl.onnx.OnnxFaceDetector;
import pe.monitorcampus.dl.onnx.OnnxObjectDetector;
import pe.monitorcampus.dl.onnx.VisionLabSamples;
import pe.monitorcampus.dl.voice.VoiceRecognizer;

/** Laboratorio local de muestras fijas. La construcción y la consulta de estado no abren motores. */
public final class SyntheticLaboratory implements AutoCloseable {
    public enum Component {
        YUNET("DJL / ONNX Runtime CPU", "ILLUSTRATED_FACE_01"),
        EMOSCAN("Java CPU", "DRAWN_EXPRESSION_01"),
        YOLOX_S("DJL / ONNX Runtime CPU", "BOTTLE_SCENE_01"),
        VOICE("Vosk / JNA CPU", "TTS_COURSES_01"),
        FIGURES("DJL / ONNX Runtime CPU", "GEOMETRIC_FIGURE_01");

        private final String engine;
        private final String sampleId;

        Component(String engine, String sampleId) {
            this.engine = engine;
            this.sampleId = sampleId;
        }

        public String sampleId() {
            return sampleId;
        }
    }

    public enum State { NOT_LOADED, READY, UNAVAILABLE, CLOSED }

    public enum Issue {
        NONE, MISSING_RESOURCE, INVALID_RESOURCE, INVALID_CONFIGURATION, ENGINE_UNAVAILABLE,
        INFERENCE_ERROR, CLOSE_ERROR
    }

    public record Status(Component component, String engine, State state, Issue issue,
                         ModelAvailability availability) {}

    private final Experiment<SyntheticImage, FaceDetector.Detections> faces = new Experiment<>(Component.YUNET);
    private final Experiment<SyntheticImage, Optional<EmotionCandidate.Prediction>> expressions =
            new Experiment<>(Component.EMOSCAN);
    private final Experiment<RgbImage, ObjectDetector.Detections> objects = new Experiment<>(Component.YOLOX_S);
    private final Experiment<String, VoiceRecognizer.Recognition> voice = new Experiment<>(Component.VOICE);
    private final Experiment<float[], ShapeOnnxSession.Scores> figures = new Experiment<>(Component.FIGURES);

    public SyntheticLaboratory() {}

    public Status status(Component component) {
        return experiment(component).status();
    }

    public List<Status> statuses() {
        return List.of(faces.status(), expressions.status(), objects.status(), voice.status(), figures.status());
    }

    public Status openYuNet(Path model) {
        return faces.open(() -> {
            var file = LabFiles.file(model);
            requireOnnx();
            var detector = OnnxFaceDetector.open(file);
            return new Experiment.Session<>(detector::detect, detector);
        });
    }

    /** Preparación explícita de los pesos pequeños de EmoScan con el corpus integrado. */
    public Status prepareEmoScan() {
        return expressions.open(() -> Experiment.Session.stateless(EmoScanClassifier.train()::evaluate));
    }

    public Status openYoloX(Path model, double threshold) {
        return objects.open(() -> {
            if (!(threshold > 0 && threshold < 1)) {
                throw new Experiment.OpenFailure(Issue.INVALID_CONFIGURATION);
            }
            var file = LabFiles.file(model);
            requireOnnx();
            var detector = OnnxObjectDetector.open(file, threshold);
            return new Experiment.Session<>(detector::detect, detector);
        });
    }

    public Status openFigures(Path model) {
        return figures.open(() -> {
            var file = LabFiles.file(model);
            requireOnnx();
            var session = ShapeOnnxSession.openFile(file);
            return new Experiment.Session<>(session::predict, session);
        });
    }

    public InferenceResult<FaceDetector.Detections> detectFaces() {
        return faces.run(VisionLabSamples::face);
    }

    public InferenceResult<Optional<EmotionCandidate.Prediction>> classifyExpression() {
        return expressions.run(EmoScanClassifier::laboratorySample);
    }

    public InferenceResult<ObjectDetector.Detections> detectObjects() {
        return objects.run(VisionLabSamples::objects);
    }

    public InferenceResult<VoiceRecognizer.Recognition> recognizeCommand() {
        return recognizeCommand("01-cursos");
    }

    public InferenceResult<FaceDetector.Detections> detectFaces(String id) {
        return faces.run(() -> FixtureInputs.face(id));
    }

    public InferenceResult<Optional<EmotionCandidate.Prediction>> classifyExpression(String id) {
        return expressions.run(() -> FixtureInputs.expression(id));
    }

    public InferenceResult<ObjectDetector.Detections> detectObjects(String id) {
        return objects.run(() -> FixtureInputs.object(id));
    }

    public InferenceResult<VoiceRecognizer.Recognition> recognizeCommand(String id) {
        return voice.run(() -> id);
    }

    public InferenceResult<ShapeOnnxSession.Scores> classifyFigure(String id) {
        return figures.run(() -> FixtureInputs.figure(id));
    }

    public InferenceResult<ShapeOnnxSession.Scores> classifyFigure() {
        return figures.run(ShapeNetwork::laboratoryFeatures);
    }

    public Status unload(Component component) {
        return experiment(component).close(false);
    }

    @Override
    public void close() {
        for (var experiment : List.of(faces, expressions, objects, voice, figures)) {
            experiment.close(true);
        }
    }

    // Punto de composición del perfil de voz y dobles de prueba en el mismo paquete.
    Experiment<String, VoiceRecognizer.Recognition> voice() {
        return voice;
    }

    Experiment<SyntheticImage, FaceDetector.Detections> faces() {
        return faces;
    }

    static Status status(Component component, State state, Issue issue) {
        var availability = state == State.READY
                ? new ModelAvailability(component.name(), ModelAvailability.State.EXPERIMENTAL, false)
                : ModelAvailability.pending(component.name());
        return new Status(component, component.engine, state, issue, availability);
    }

    private Experiment<?, ?> experiment(Component component) {
        return switch (component) {
            case YUNET -> faces;
            case EMOSCAN -> expressions;
            case YOLOX_S -> objects;
            case VOICE -> voice;
            case FIGURES -> figures;
        };
    }

    private static void requireOnnx() throws Experiment.OpenFailure {
        if (!OnnxAddModel.isEngineRegistered()) {
            throw new Experiment.OpenFailure(Issue.ENGINE_UNAVAILABLE);
        }
    }
}
