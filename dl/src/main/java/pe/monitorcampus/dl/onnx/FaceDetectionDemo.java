package pe.monitorcampus.dl.onnx;

import com.sun.management.OperatingSystemMXBean;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.FaceDetector.Detection;
import pe.monitorcampus.dl.FaceDetector.Detections;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.SyntheticImage;

/** Demostración fuera de línea con las escenas procedurales incluidas. */
public final class FaceDetectionDemo {
    private static final int WARMUPS = 10;
    private static final int SAMPLES = 100;
    private static final double MATCH_IOU = 0.5;

    private FaceDetectionDemo() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Provide the local YuNet file and a directory for synthetic PNGs");
        }
        Path directory = Files.createDirectories(Path.of(args[1]));
        var scenes = SyntheticFaces.scenes();
        for (var scene : scenes) {
            writePng(scene.image(), directory.resolve(scene.name() + "-entrada.png"));
        }
        memory("before_open");
        long start = System.nanoTime();
        try (var detector = OnnxFaceDetector.open(Path.of(args[0]))) {
            System.out.printf(Locale.ROOT, "engine=OnnxRuntime %s device=CPU load_ms=%.3f%n",
                    detector.engineVersion(), milliseconds(System.nanoTime() - start));
            memory("after_open");

            int tp = 0;
            int fp = 0;
            int fn = 0;
            SyntheticImage benchmarkImage = null;
            List<Detection> benchmarkDetections = List.of();
            for (var scene : scenes) {
                BufferedImage source = ImageIO.read(directory.resolve(scene.name() + "-entrada.png").toFile());
                if (source == null) {
                    throw new IOException("Cannot read generated PNG for " + scene.name());
                }
                SyntheticImage image = SyntheticFaces.raster(source);
                var result = requireSuccess(detector.detect(image));
                var detections = result.value().detections();
                if (benchmarkImage == null) {
                    benchmarkImage = image;
                    benchmarkDetections = detections;
                    System.out.printf(Locale.ROOT, "first_inference_ms=%.3f%n", milliseconds(result.latencyNanos()));
                    memory("after_first");
                }
                System.out.printf(Locale.ROOT, "scene=%s size=%dx%d reference=%s detections=%d latency_ms=%.3f%n",
                        scene.name(), image.width(), image.height(), scene.reference(), detections.size(),
                        milliseconds(result.latencyNanos()));
                int matched = match(scene.reference(), detections);
                tp += matched;
                fp += detections.size() - matched;
                fn += scene.reference().size() - matched;
                annotate(source, scene.reference(), detections, directory.resolve(scene.name() + "-detecciones.png"));
            }
            System.out.printf(Locale.ROOT, "quality images=%d tp=%d fp=%d fn=%d iou_threshold=%.2f%n",
                    scenes.size(), tp, fp, fn, MATCH_IOU);
            benchmark(detector, benchmarkImage, benchmarkDetections);
        }
        memory("after_close");
    }

    private static void benchmark(OnnxFaceDetector detector, SyntheticImage image, List<Detection> expected) {
        for (int i = 0; i < WARMUPS; i++) {
            checkedLatency(detector, image, expected);
        }
        memory("after_warmup");
        long[] samples = new long[SAMPLES];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = checkedLatency(detector, image, expected);
        }
        memory("after_samples");
        Arrays.sort(samples);
        int middle = samples.length / 2;
        double median = (samples[middle - 1] + samples[middle]) / 2.0;
        double mean = Arrays.stream(samples).average().orElseThrow();
        int p95 = (int) Math.ceil(0.95 * samples.length) - 1;
        System.out.printf(Locale.ROOT,
                "warmups=%d samples=%d stable=%d warm_latency_ms min=%.3f max=%.3f mean=%.3f median=%.3f p95=%.3f%n",
                WARMUPS, SAMPLES, WARMUPS + SAMPLES, milliseconds(samples[0]), milliseconds(samples[samples.length - 1]),
                milliseconds(mean), milliseconds(median), milliseconds(samples[p95]));
    }

    private static long checkedLatency(OnnxFaceDetector detector, SyntheticImage image, List<Detection> expected) {
        var result = requireSuccess(detector.detect(image));
        if (!expected.equals(result.value().detections())) {
            throw new IllegalStateException("Repeated inference changed the synthetic detections");
        }
        return result.latencyNanos();
    }

    private static InferenceResult.Success<Detections> requireSuccess(InferenceResult<Detections> result) {
        if (result instanceof InferenceResult.Success<Detections> success) {
            return success;
        }
        throw new IllegalStateException("Synthetic inference failed: " + result);
    }

    private static int match(List<BoundingBox> reference, List<Detection> detections) {
        boolean[] used = new boolean[reference.size()];
        int matches = 0;
        for (var detection : detections) {
            double bestOverlap = 0;
            int best = -1;
            for (int i = 0; i < reference.size(); i++) {
                double overlap = iou(detection.box(), reference.get(i));
                if (!used[i] && overlap > bestOverlap) {
                    bestOverlap = overlap;
                    best = i;
                }
            }
            boolean matched = best >= 0 && bestOverlap >= MATCH_IOU;
            if (matched) {
                used[best] = true;
                matches++;
            }
            System.out.printf(Locale.ROOT, "  box=%s confidence=%.6f best_available_iou=%.4f matched=%s%n",
                    detection.box(), detection.confidence().value(), bestOverlap, matched);
        }
        return matches;
    }

    static double iou(BoundingBox a, BoundingBox b) {
        int width = Math.max(0, Math.min(a.x() + a.width(), b.x() + b.width()) - Math.max(a.x(), b.x()));
        int height = Math.max(0, Math.min(a.y() + a.height(), b.y() + b.height()) - Math.max(a.y(), b.y()));
        double overlap = (double) width * height;
        return overlap / ((double) a.width() * a.height() + (double) b.width() * b.height() - overlap);
    }

    private static void annotate(BufferedImage source, List<BoundingBox> reference,
                                 List<Detection> detections, Path path) throws IOException {
        var annotated = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = annotated.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
            g.setColor(new Color(255, 174, 62));
            g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {6, 4}, 0));
            for (var box : reference) {
                g.drawRect(box.x(), box.y(), box.width() - 1, box.height() - 1);
            }
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            g.setStroke(new BasicStroke(2.5f));
            g.setColor(new Color(62, 255, 134));
            for (Detection detection : detections) {
                var box = detection.box();
                g.drawRect(box.x(), box.y(), box.width() - 1, box.height() - 1);
                g.drawString(String.format(Locale.ROOT, "%.3f", detection.confidence().value()),
                        box.x() + 3, Math.max(15, box.y() - 3));
            }
        } finally {
            g.dispose();
        }
        writePng(annotated, path);
    }

    private static void writePng(BufferedImage image, Path path) throws IOException {
        if (!ImageIO.write(image, "PNG", path.toFile())) {
            throw new IOException("No PNG writer available");
        }
    }

    private static double milliseconds(double nanos) {
        return nanos / 1_000_000.0;
    }

    private static void memory(String stage) {
        long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        var os = ManagementFactory.getOperatingSystemMXBean();
        long process = os instanceof OperatingSystemMXBean extended ? extended.getCommittedVirtualMemorySize() : -1;
        System.out.printf(Locale.ROOT, "memory stage=%s heap_used_bytes=%d process_virtual_committed_bytes=%d%n",
                stage, heap, process);
    }
}
