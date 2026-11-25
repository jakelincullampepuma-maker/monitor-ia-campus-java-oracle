package pe.monitorcampus.dl.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.neural.ShapeOnnxSession;

import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

/** Demostración local secuencial. Cada modelo se libera antes de abrir el siguiente. */
public final class LaboratoryDemo {
    private LaboratoryDemo() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 4) {
            throw new IllegalArgumentException("Expected output, YuNet, YOLOX and figures");
        }
        run(args, lab -> lab.voice().open(() -> {
            throw new Experiment.OpenFailure(Issue.ENGINE_UNAVAILABLE);
        }));
    }

    static void run(String[] args, Function<SyntheticLaboratory, Status> voice) throws IOException {
        Path output = Files.createDirectories(Path.of(args[0]));
        var lines = new ArrayList<String>();
        lines.add("component,fixture,engine,open_state,open_issue,load_ns,result,inference_ns,close_state,close_issue,activated");
        try (var lab = new SyntheticLaboratory()) {
            evaluate(output, lines, lab, Component.YUNET, () -> lab.openYuNet(Path.of(args[1])), lab::detectFaces);
            evaluate(output, lines, lab, Component.EMOSCAN, lab::prepareEmoScan, lab::classifyExpression);
            evaluate(output, lines, lab, Component.YOLOX_S, () -> lab.openYoloX(Path.of(args[2]), 0.50), lab::detectObjects);
            evaluate(output, lines, lab, Component.VOICE, () -> voice.apply(lab), lab::recognizeCommand);
            evaluate(output, lines, lab, Component.FIGURES, () -> lab.openFigures(Path.of(args[3])), lab::classifyFigure);
        }
        Files.write(output.resolve("resumen.csv"), lines);
    }

    private static void evaluate(Path output, ArrayList<String> lines, SyntheticLaboratory lab, Component component,
                                 Supplier<Status> opener, Supplier<InferenceResult<?>> infer) throws IOException {
        long started = System.nanoTime();
        Status open;
        try {
            open = opener.get();
        } catch (InvalidPathException malformed) {
            open = SyntheticLaboratory.status(component, State.UNAVAILABLE, Issue.INVALID_CONFIGURATION);
        }
        long loadNanos = System.nanoTime() - started;
        InferenceResult<?> result;
        Status closed;
        try {
            result = infer.get();
        } finally {
            closed = lab.unload(component);
        }
        String outcome = switch (result) {
            case InferenceResult.Success<?> success -> "SUCCESS";
            case InferenceResult.Failure<?> failure -> failure.reason().name();
        };
        String row = String.format(Locale.ROOT, "%s,%s,%s,%s,%s,%d,%s,%d,%s,%s,%b",
                component, component.sampleId(), open.engine(), open.state(), open.issue(), loadNanos, outcome, result.latencyNanos(),
                closed.state(), closed.issue(), open.availability().activated());
        String detail = row + System.lineSeparator() + result + System.lineSeparator();
        if (result instanceof InferenceResult.Success<?> success && success.value() instanceof ShapeOnnxSession.Scores scores) {
            detail += "figure=" + scores.predictedFigure() + System.lineSeparator();
        }
        Files.writeString(output.resolve(component.name().toLowerCase(Locale.ROOT) + ".txt"), detail);
        lines.add(row);
        System.out.print(detail);
    }
}
