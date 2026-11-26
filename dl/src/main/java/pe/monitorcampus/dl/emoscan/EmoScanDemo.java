package pe.monitorcampus.dl.emoscan;

import com.sun.management.OperatingSystemMXBean;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import javax.imageio.ImageIO;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.EmotionCandidate.Expression;
import pe.monitorcampus.dl.EmotionCandidate.Prediction;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.SyntheticImage;

/** Evalúa la partición cerrada y exporta cada observación del experimento. */
public final class EmoScanDemo {
    private static final int WARMUPS = 10;
    private static final int SAMPLES = 100;

    private EmoScanDemo() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Provide an output directory for the synthetic evaluation");
        }
        Path output = Files.createDirectories(Path.of(args[0]));
        memory("before_train");
        long start = System.nanoTime();
        var model = EmoScanClassifier.train();
        System.out.printf(Locale.ROOT, "train_and_validate_ms=%.3f threshold=%.2f margin=%.2f%n",
                millis(System.nanoTime() - start), model.policy().minimum(), model.policy().margin());
        memory("after_train");

        var test = SyntheticExpressions.generate(SyntheticExpressions.Split.TEST);
        SyntheticImage referenceImage = test.getFirst().image();
        var first = requireSuccess(model.evaluate(referenceImage));
        System.out.printf(Locale.ROOT, "first_inference_ms=%.3f%n", millis(first.latencyNanos()));
        memory("after_first");
        benchmark(model, referenceImage, first.value());
        var neural = new ExpressionMetrics();
        var baseline = new ExpressionMetrics();
        StringBuilder rows = new StringBuilder("id,kind,expected,neural,score,baseline,latency_ns\n");
        for (var sample : test) {
            var result = requireSuccess(model.evaluate(sample.image()));
            var predicted = result.value().map(Prediction::expression);
            var rule = EmoScanClassifier.baseline(sample.image());
            neural.add(sample.label(), predicted);
            baseline.add(sample.label(), rule);
            rows.append(String.format(Locale.ROOT, "%s,%s,%s,%s,%s,%s,%d%n", sample.id(), sample.kind(),
                    label(sample.label()), label(predicted), score(result.value()), label(rule), result.latencyNanos()));
            render(sample, result, rule, output.resolve(sample.id() + ".png"));
        }
        Files.writeString(output.resolve("resultados.csv"), rows);
        printMetrics("neural", neural);
        printMetrics("baseline", baseline);
    }

    private static void printMetrics(String name, ExpressionMetrics metrics) {
        System.out.printf(Locale.ROOT, "%s total=%d accuracy=%.6f coverage=%.6f abstentions=%d%n", name,
                metrics.total(), metrics.labelledAccuracy(), metrics.coverage(),
                metrics.columnTotal(ExpressionMetrics.ABSTENTION));
        for (int i = 0; i <= ExpressionMetrics.ABSTENTION; i++) {
            String rowName = i == ExpressionMetrics.ABSTENTION ? "ABSTAIN" : Expression.values()[i].name();
            int[] row = new int[ExpressionMetrics.ABSTENTION + 1];
            for (int j = 0; j < row.length; j++) {
                row[j] = metrics.count(i, j);
            }
            System.out.printf("%s row=%s %s%n", name, rowName, Arrays.toString(row));
            if (i != ExpressionMetrics.ABSTENTION) {
                System.out.printf(Locale.ROOT, "%s class=%s precision=%.6f recall=%.6f f1=%.6f%n", name, rowName,
                        metrics.precision(i), metrics.recall(i), metrics.f1(i));
            }
        }
    }

    private static void benchmark(EmoScanClassifier model, SyntheticImage image, Optional<Prediction> expected) {
        for (int i = 0; i < WARMUPS; i++) {
            checkedLatency(model, image, expected);
        }
        memory("after_warmup");
        long[] samples = new long[SAMPLES];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = checkedLatency(model, image, expected);
        }
        memory("after_samples");
        Arrays.sort(samples);
        int mid = samples.length / 2;
        double median = (samples[mid] + samples[mid - 1]) / 2.0;
        int p95 = (int) Math.ceil(0.95 * samples.length) - 1;
        System.out.printf(Locale.ROOT,
                "warmups=%d samples=%d stable=%d latency_ms min=%.6f max=%.6f mean=%.6f median=%.6f p95=%.6f%n",
                WARMUPS, SAMPLES, WARMUPS + SAMPLES, millis(samples[0]), millis(samples[samples.length - 1]),
                millis(Arrays.stream(samples).average().orElseThrow()), millis(median), millis(samples[p95]));
    }

    private static long checkedLatency(EmoScanClassifier model, SyntheticImage image, Optional<Prediction> expected) {
        var result = requireSuccess(model.evaluate(image));
        if (!expected.equals(result.value())) {
            throw new IllegalStateException("Inconsistent evaluation of the same synthetic image");
        }
        return result.latencyNanos();
    }

    private static InferenceResult.Success<Optional<Prediction>> requireSuccess(
            InferenceResult<Optional<Prediction>> result) {
        if (result instanceof InferenceResult.Success<Optional<Prediction>> success) {
            return success;
        }
        throw new IllegalStateException("EmoScan evaluation failed: " + result);
    }

    private static void render(SyntheticExpressions.Sample sample, InferenceResult.Success<Optional<Prediction>> result,
                               Optional<Expression> baseline, Path file) throws IOException {
        var image = sample.image();
        var original = new BufferedImage(image.width(), image.height(), BufferedImage.TYPE_BYTE_GRAY);
        original.getRaster().setDataElements(0, 0, image.width(), image.height(), image.pixels());
        var card = new BufferedImage(620, 242, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = card.createGraphics();
        try {
            g.setColor(new Color(22, 30, 40));
            g.fillRect(0, 0, card.getWidth(), card.getHeight());
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
            g.setColor(Color.WHITE);
            g.drawString("EmoScan · " + sample.id(), 18, 30);
            int width = image.width() * 3 / 2;
            int height = image.height() * 3 / 2;
            g.drawImage(original, 18, 49, width, height, null);
            g.setColor(new Color(255, 207, 91));
            g.setStroke(new BasicStroke(2));
            ExpressionGeometry.extract(image).map(ExpressionGeometry.Features::box)
                    .ifPresent(box -> drawCrop(g, box, width / (double) image.width(), height / (double) image.height()));
            var predicted = result.value().map(Prediction::expression);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
            g.setColor(new Color(218, 230, 245));
            g.drawString("Esperada  " + label(sample.label()), 234, 67);
            g.drawString("Red  " + label(predicted), 234, 97);
            g.drawString("Puntuación  " + (result.value().isPresent() ? score(result.value()) : "—"), 234, 127);
            g.drawString("Regla geométrica  " + label(baseline), 234, 157);
            g.drawString(String.format(Locale.ROOT, "Latencia  %.3f ms", millis(result.latencyNanos())), 234, 187);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            g.drawString("Ilustración sintética · referencia de geometría visible", 234, 218);
        } finally {
            g.dispose();
        }
        if (!ImageIO.write(card, "PNG", file.toFile())) {
            throw new IOException("PNG writer unavailable");
        }
    }

    private static void drawCrop(Graphics2D g, BoundingBox box, double sx, double sy) {
        g.drawRect(18 + (int) Math.round(box.x() * sx), 49 + (int) Math.round(box.y() * sy),
                (int) Math.round(box.width() * sx) - 1, (int) Math.round(box.height() * sy) - 1);
    }

    private static String label(Optional<Expression> value) {
        return value.map(Enum::name).orElse("ABSTENCION");
    }

    private static String score(Optional<Prediction> value) {
        return value.map(prediction -> String.format(Locale.ROOT, "%.6f", prediction.confidence().value())).orElse("");
    }

    private static double millis(double nanos) {
        return nanos / 1_000_000.0;
    }

    private static void memory(String stage) {
        long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        var os = ManagementFactory.getOperatingSystemMXBean();
        long process = os instanceof OperatingSystemMXBean extended ? extended.getCommittedVirtualMemorySize() : -1;
        System.out.printf(Locale.ROOT, "memory stage=%s heap_bytes=%d process_committed_bytes=%d%n", stage, heap, process);
    }
}
