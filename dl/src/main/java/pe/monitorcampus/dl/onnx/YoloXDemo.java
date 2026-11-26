package pe.monitorcampus.dl.onnx;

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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.ObjectCategory;
import pe.monitorcampus.dl.ObjectDetector.Detection;
import pe.monitorcampus.dl.ObjectDetector.Detections;
import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.onnx.ObjectEvaluation.Event;

/** Selecciona confianza en desarrollo, evalúa la partición cerrada y exporta sus resultados. */
public final class YoloXDemo {
    private static final double[] THRESHOLDS = {0.50, 0.35, 0.25, 0.15, 0.10};
    private static final int WARMUPS = 10;
    private static final int SAMPLES = 100;

    private YoloXDemo() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Provide the verified YOLOX-S file and an output directory");
        }
        Path model = Path.of(args[0]);
        Path output = Files.createDirectories(Path.of(args[1]));
        memory("before_development");
        double threshold = selectThreshold(model);
        var scenes = SyntheticObjects.test();
        var firstInput = scenes.getFirst().rgb();
        memory("before_load");
        long start = System.nanoTime();
        try (var detector = OnnxObjectDetector.open(model, threshold)) {
            System.out.printf(Locale.ROOT, "engine=OnnxRuntime %s device=CPU load_ms=%.3f threshold=%.2f%n",
                    detector.engineVersion(), millis(System.nanoTime() - start), threshold);
            memory("after_load");
            var first = success(detector.detect(firstInput));
            System.out.printf(Locale.ROOT, "first_inference_ms=%.3f%n", millis(first.latencyNanos()));
            memory("after_first");
            benchmark(detector, firstInput, first.value());
            evaluate(detector, scenes, first, output, threshold);
        }
        memory("after_close");
    }

    private static double selectThreshold(Path model) throws IOException {
        var scenes = SyntheticObjects.development();
        List<List<Detection>> predictions = new ArrayList<>();
        double floor = THRESHOLDS[THRESHOLDS.length - 1];
        long start = System.nanoTime();
        try (var detector = OnnxObjectDetector.open(model, floor)) {
            System.out.printf(Locale.ROOT, "first_load_ms=%.3f%n", millis(System.nanoTime() - start));
            for (var scene : scenes) {
                predictions.add(success(detector.detect(scene.rgb())).value().detections());
            }
        }
        double selected = THRESHOLDS[0];
        double best = -1;
        for (double threshold : THRESHOLDS) {
            List<Event> events = new ArrayList<>();
            for (int i = 0; i < scenes.size(); i++) {
                var above = predictions.get(i).stream().filter(item -> item.confidence().value() > threshold).toList();
                events.addAll(ObjectEvaluation.match(scenes.get(i).labels(), above));
            }
            var stats = ObjectEvaluation.summarize(events);
            System.out.printf(Locale.ROOT, "development threshold=%.2f tp=%d fp=%d fn=%d f1=%.6f%n",
                    threshold, stats.tp(), stats.fp(), stats.fn(), stats.f1());
            if (stats.f1() > best) {
                selected = threshold;
                best = stats.f1();
            }
        }
        return selected;
    }

    private static void evaluate(OnnxObjectDetector detector, List<SyntheticObjects.Scene> scenes,
                                 InferenceResult.Success<Detections> first, Path output, double threshold)
            throws IOException {
        List<Event> all = new ArrayList<>();
        StringBuilder csv = new StringBuilder("scene,width,height,reference_count,detection_count,latency_ns,threshold,"
                + "status,category,pred_x,pred_y,pred_w,pred_h,confidence,ref_x,ref_y,ref_w,ref_h,iou\n");
        for (int index = 0; index < scenes.size(); index++) {
            var scene = scenes.get(index);
            var result = index == 0 ? first : success(detector.detect(scene.rgb()));
            var predictions = result.value().detections();
            var events = ObjectEvaluation.match(scene.labels(), predictions);
            var stats = ObjectEvaluation.summarize(events);
            all.addAll(events);
            var prefix = String.format(Locale.ROOT, "%s,%d,%d,%d,%d,%d,%.2f,", scene.name(), scene.image().getWidth(),
                    scene.image().getHeight(), scene.labels().size(), predictions.size(), result.latencyNanos(), threshold);
            if (events.isEmpty()) {
                csv.append(prefix).append("EMPTY").append(",".repeat(11)).append('\n');
            }
            for (Event event : events) {
                Detection detected = event.prediction();
                csv.append(prefix).append(event.status()).append(',').append(event.category()).append(',')
                        .append(boxFields(detected == null ? null : detected.box())).append(',')
                        .append(detected == null ? "" : number(detected.confidence().value())).append(',')
                        .append(boxFields(event.reference() == null ? null : event.reference().box())).append(',')
                        .append(detected == null ? "" : number(event.iou())).append('\n');
            }
            System.out.printf(Locale.ROOT, "scene=%s gt=%d detections=%d tp=%d fp=%d fn=%d ms=%.3f%n",
                    scene.name(), scene.labels().size(), predictions.size(), stats.tp(), stats.fp(), stats.fn(),
                    millis(result.latencyNanos()));
            writePng(scene.image(), output.resolve(scene.name() + "-entrada.png"));
            annotate(scene, result, stats, output.resolve(scene.name() + "-detecciones.png"));
        }
        Files.writeString(output.resolve("resultados.csv"), csv);
        printMetrics("total", ObjectEvaluation.summarize(all));
        for (ObjectCategory category : ObjectCategory.values()) {
            printMetrics(category.name(), ObjectEvaluation.summarize(all.stream()
                    .filter(event -> event.category() == category).toList()));
        }
    }

    private static void printMetrics(String label, ObjectEvaluation.Metrics result) {
        System.out.printf(Locale.ROOT, "metrics %s tp=%d fp=%d fn=%d precision=%.6f recall=%.6f f1=%.6f iou=%.6f%n",
                label, result.tp(), result.fp(), result.fn(), result.precision(), result.recall(), result.f1(),
                result.meanMatchedIou());
    }

    private static void benchmark(OnnxObjectDetector detector, RgbImage image, Detections expected) {
        for (int i = 0; i < WARMUPS; i++) {
            checkedLatency(detector, image, expected);
        }
        memory("after_warmup");
        long[] times = new long[SAMPLES];
        for (int i = 0; i < times.length; i++) {
            times[i] = checkedLatency(detector, image, expected);
        }
        memory("after_samples");
        Arrays.sort(times);
        double midpoint = (times[SAMPLES / 2] + times[SAMPLES / 2 - 1]) / 2.0;
        int p95 = (int) Math.ceil(0.95 * SAMPLES) - 1;
        System.out.printf(Locale.ROOT,
                "warmups=%d samples=%d stable=%d latency_ms min=%.3f max=%.3f mean=%.3f median=%.3f p95=%.3f%n",
                WARMUPS, SAMPLES, WARMUPS + SAMPLES, millis(times[0]), millis(times[SAMPLES - 1]),
                millis(Arrays.stream(times).average().orElseThrow()), millis(midpoint), millis(times[p95]));
    }

    private static long checkedLatency(OnnxObjectDetector detector, RgbImage image, Detections expected) {
        var result = success(detector.detect(image));
        if (!expected.equals(result.value())) {
            throw new IllegalStateException("Repeated predictions changed");
        }
        return result.latencyNanos();
    }

    private static InferenceResult.Success<Detections> success(InferenceResult<Detections> result) {
        if (result instanceof InferenceResult.Success<Detections> value) {
            return value;
        }
        throw new IllegalStateException("Object inference failed: " + result);
    }

    private static void annotate(SyntheticObjects.Scene scene, InferenceResult.Success<Detections> result,
                                 ObjectEvaluation.Metrics stats, Path path) throws IOException {
        int top = 46;
        int width = Math.max(490, scene.image().getWidth());
        int left = (width - scene.image().getWidth()) / 2;
        var image = new BufferedImage(width, top + scene.image().getHeight() + 42, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(new Color(24, 32, 45));
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            g.drawString(scene.name(), 13, 23);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.drawString(String.format(Locale.ROOT, "%d detecciones · %.2f ms · TP %d / FP %d / FN %d",
                    result.value().detections().size(), millis(result.latencyNanos()), stats.tp(), stats.fp(), stats.fn()),
                    13, 40);
            g.drawImage(scene.image(), left, top, null);
            g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {5, 4}, 0));
            g.setColor(new Color(255, 173, 54));
            for (var ref : scene.labels()) {
                drawBox(g, ref.box(), left, top);
                g.drawString(ref.category().name(), left + ref.box().x(), top + ref.box().y() + 14);
            }
            g.setStroke(new BasicStroke(2.5f));
            g.setColor(new Color(17, 200, 102));
            for (var detection : result.value().detections()) {
                drawBox(g, detection.box(), left, top);
                g.drawString(String.format(Locale.ROOT, "%s %.3f", detection.category(), detection.confidence().value()),
                        left + detection.box().x(), top + Math.max(12, detection.box().y() - 3));
            }
            g.setColor(Color.WHITE);
            g.drawString("Naranja: referencia   Verde: predicción   Escena sintética sin personas",
                    13, image.getHeight() - 15);
        } finally {
            g.dispose();
        }
        writePng(image, path);
    }

    private static void drawBox(Graphics2D g, BoundingBox box, int left, int top) {
        g.drawRect(left + box.x(), top + box.y(), box.width() - 1, box.height() - 1);
    }

    private static void writePng(BufferedImage image, Path path) throws IOException {
        if (!ImageIO.write(image, "PNG", path.toFile())) {
            throw new IOException("PNG writer unavailable");
        }
    }

    private static String boxFields(BoundingBox box) {
        return box == null ? ",,," : box.x() + "," + box.y() + "," + box.width() + "," + box.height();
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.6f", value);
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
