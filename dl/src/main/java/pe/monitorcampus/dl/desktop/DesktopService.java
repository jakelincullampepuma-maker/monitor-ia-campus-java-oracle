package pe.monitorcampus.dl.desktop;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.SyntheticImage;
import pe.monitorcampus.dl.emoscan.EmoScanClassifier;
import pe.monitorcampus.dl.lab.EvidenceStore;
import pe.monitorcampus.dl.lab.SyntheticLaboratory;
import pe.monitorcampus.dl.neural.ShapeNetwork;
import pe.monitorcampus.dl.onnx.VisionLabSamples;
import static pe.monitorcampus.dl.desktop.Presentation.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

final class DesktopService implements AutoCloseable {
    @FunctionalInterface
    interface VoiceLoader {
        Status load(SyntheticLaboratory laboratory, Path model, EvidenceStore evidence);
    }

    private final SyntheticLaboratory lab = new SyntheticLaboratory();
    private final DesktopConfig config;
    private final EvidenceStore evidence;
    private final VoiceLoader voiceLoader;
    private Clip clip;

    DesktopService(DesktopConfig config, VoiceLoader voiceLoader) {
        this.config = config;
        this.voiceLoader = voiceLoader;
        this.evidence = new EvidenceStore(config.evidence());
    }

    List<Status> statuses() {
        return lab.statuses();
    }

    boolean voiceProfile() {
        return voiceLoader != null;
    }

    Status open(Component component) {
        return switch (component) {
            case YUNET -> lab.openYuNet(config.yuNet());
            case EMOSCAN -> lab.prepareEmoScan();
            case YOLOX_S -> lab.openYoloX(config.yolo(), config.threshold());
            case FIGURES -> lab.openFigures(config.figures());
            case VOICE -> voiceLoader == null ? lab.status(component) : voiceLoader.load(lab, config.voice(), evidence);
        };
    }

    Status unload(Component component) {
        return lab.unload(component);
    }

    History history() {
        return new History(evidence);
    }

    Result run(Mode mode, Component component, Catalog.Sample sample) {
        if (mode == Mode.HISTORY) {
            try {
                return history().sample(component, sample);
            } catch (IOException | RuntimeException failure) {
                return Result.failure(mode, "Evidencia ausente, inválida o fuera del inventario. Revise evidence.dir.");
            }
        }
        if (lab.status(component).state() != State.READY) {
            return Result.failure(mode, "El componente requiere una carga explícita antes de ejecutar.");
        }

        var rows = new ArrayList<Row>();
        rows.add(new Row("Referencia", translated(sample.expected())));
        BufferedImage original = null;
        BufferedImage annotated = null;
        InferenceResult<?> outcome;
        switch (component) {
            case YUNET -> {
                var scene = VisionLabSamples.faces().stream().filter(item -> item.id().equals(sample.id())).findFirst().orElseThrow();
                original = scene.image();
                var result = lab.detectFaces(sample.id());
                outcome = result;
                if (result instanceof InferenceResult.Success(var value, var elapsed)) {
                    var marks = value.detections().stream().map(item -> new Drawing.Mark(item.box(),
                            "Rostro " + format(item.confidence().value(), 3))).toList();
                    annotated = Drawing.annotate(original, marks);
                    rows.add(new Row("Detecciones", Integer.toString(marks.size())));
                    value.detections().stream().mapToDouble(item -> item.confidence().value()).max()
                            .ifPresent(score -> rows.add(new Row("Confianza máxima", format(score, 3))));
                    if (marks.size() < scene.references().size()) {
                        rows.add(new Row("Observación", "Al menos una referencia quedó sin detectar"));
                    }
                    marks.forEach(mark -> rows.add(new Row(mark.caption(), box(mark.box()))));
                }
            }
            case EMOSCAN -> {
                var drawing = EmoScanClassifier.laboratoryDrawings().stream()
                        .filter(item -> item.id().equals(sample.id())).findFirst().orElseThrow();
                original = grayscale(drawing.image());
                var result = lab.classifyExpression(sample.id());
                outcome = result;
                if (result instanceof InferenceResult.Success(var value, var elapsed)) {
                    String prediction = value.map(item -> item.expression().name()).orElse("ABSTENCIÓN");
                    rows.add(new Row("Predicción", translated(prediction)));
                    value.ifPresent(item -> rows.add(new Row("Puntuación", format(item.confidence().value(), 4))));
                    rows.add(new Row("Resultado", comparison(translated(sample.expected()), translated(prediction))));
                }
            }
            case YOLOX_S -> {
                var scene = VisionLabSamples.objectScenes().stream().filter(item -> item.id().equals(sample.id())).findFirst().orElseThrow();
                original = scene.image();
                var result = lab.detectObjects(sample.id());
                outcome = result;
                if (result instanceof InferenceResult.Success(var value, var elapsed)) {
                    var marks = value.detections().stream().map(item -> new Drawing.Mark(item.box(),
                            translated(item.category().name()) + " " + format(item.confidence().value(), 3))).toList();
                    annotated = Drawing.annotate(original, marks);
                    var counts = scene.evaluate(value);
                    rows.add(new Row("Detecciones", Integer.toString(marks.size())));
                    rows.add(new Row("Verdaderos / falsos positivos", counts.truePositives() + " / " + counts.falsePositives()));
                    rows.add(new Row("Falsos negativos", Integer.toString(counts.falseNegatives())));
                    rows.add(new Row("Umbral de confianza", format(config.threshold(), 2)));
                    marks.forEach(mark -> rows.add(new Row(mark.caption(), box(mark.box()))));
                }
            }
            case VOICE -> {
                var result = lab.recognizeCommand(sample.id());
                outcome = result;
                if (result instanceof InferenceResult.Success(var value, var elapsed)) {
                    rows.add(new Row("Transcripción esperada", History.blank(sample.phrase())));
                    rows.add(new Row("Transcripción obtenida", History.blank(value.transcript())));
                    rows.add(new Row("Intención", translated(value.intent().name())));
                    rows.add(new Row("Resultado", comparison(translated(sample.expected()), translated(value.intent().name()))));
                    rows.add(new Row("Duración de la muestra", format(value.audioSeconds(), 3) + " s"));
                }
            }
            case FIGURES -> {
                var figure = ShapeNetwork.laboratoryFigures().stream()
                        .filter(item -> item.id().equals(sample.id())).findFirst().orElseThrow();
                original = figure.image();
                var result = lab.classifyFigure(sample.id());
                outcome = result;
                if (result instanceof InferenceResult.Success(var value, var elapsed)) {
                    rows.add(new Row("Clase obtenida", translated(value.predictedFigure().name())));
                    rows.add(new Row("Puntuación ganadora", format(value.values()[value.predictedFigure().ordinal()], 6)));
                    rows.add(new Row("Círculo", format(value.circle(), 6)));
                    rows.add(new Row("Triángulo", format(value.triangle(), 6)));
                    rows.add(new Row("Cuadrado", format(value.square(), 6)));
                    rows.add(new Row("Interpretación", figure.expected().isEmpty()
                            ? "Control ambiguo sin etiqueta · excluido de la exactitud"
                            : comparison(translated(sample.expected()), translated(value.predictedFigure().name()))));
                }
            }
            default -> throw new IllegalArgumentException("Componente no reconocido");
        }
        if (outcome instanceof InferenceResult.Failure<?> failure) {
            return Result.failure(mode, failure.reason() == InferenceResult.FailureReason.UNAVAILABLE
                    ? "Sesión o muestra verificada indisponible." : "El motor devolvió un error al procesar la muestra.");
        }
        rows.add(new Row("Latencia del motor", format(outcome.latencyNanos() / 1e6, 3) + " ms"));
        return new Result(mode, component, sample.title(), "Ejecución local completada · " + sample.id(), rows, original, annotated);
    }

    private static String box(BoundingBox box) {
        return "(%d, %d) · %d × %d px".formatted(box.x(), box.y(), box.width(), box.height());
    }

    private static BufferedImage grayscale(SyntheticImage raster) {
        var result = new BufferedImage(raster.width(), raster.height(), BufferedImage.TYPE_BYTE_GRAY);
        result.getRaster().setDataElements(0, 0, raster.width(), raster.height(), raster.pixels());
        return result;
    }

    void play(String id) throws Exception {
        stopAudio();
        byte[] bytes = evidence.wav(id);
        try (var stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes))) {
            Clip next = AudioSystem.getClip();
            try {
                next.open(stream);
                next.start();
                clip = next;
            } catch (Exception failure) {
                next.close();
                throw failure;
            }
        }
    }

    void stopAudio() {
        if (clip != null) {
            try {
                clip.stop();
            } finally {
                clip.close();
                clip = null;
            }
        }
    }

    @Override
    public void close() {
        try {
            stopAudio();
        } finally {
            lab.close();
        }
    }
}
