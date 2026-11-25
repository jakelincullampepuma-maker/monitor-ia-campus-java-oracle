package pe.monitorcampus.dl.neural;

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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.neural.ShapeNetwork.Epoch;
import pe.monitorcampus.dl.neural.ShapeNetwork.Figure;
import pe.monitorcampus.dl.neural.ShapeOnnxSession.Scores;

public final class ShapeDemo {
    private static final Figure[] LABELS = Figure.values();
    private static final Color CYAN = new Color(110, 208, 230);
    private static final Color ORANGE = new Color(255, 190, 106);
    private static final double PARITY_TOLERANCE = 1e-5;

    private ShapeDemo() {}

    public static void main(String[] args) throws IOException, NoSuchAlgorithmException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Provide the evidence directory and an external ONNX artifact path");
        }
        Path output = Files.createDirectories(Path.of(args[0]));
        Path examples = Files.createDirectories(output.resolve("ejemplos"));
        memory("before");
        long start = System.nanoTime();
        var training = ShapeNetwork.train();
        double trainingMillis = (System.nanoTime() - start) / 1e6;
        var selected = training.history().get(training.selectedEpoch() - 1);
        System.out.printf(Locale.ROOT,
                "shapes training_ms=%.3f selected_epoch=%d train_loss=%.6f val_loss=%.6f train_accuracy=%.6f val_accuracy=%.6f%n",
                trainingMillis, selected.index(), selected.trainLoss(), selected.validationLoss(),
                selected.trainAccuracy(), selected.validationAccuracy());
        memory("trained");
        byte[] serialized = training.network().toOnnx();
        Files.write(Path.of(args[1]), serialized);
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(serialized));
        System.out.printf("shapes onnx_bytes=%d sha256=%s%n", serialized.length, sha);
        var data = ShapeCorpus.create(ShapeCorpus.Split.TEST);
        var reference = ShapeNetwork.features(data.getFirst().image());
        start = System.nanoTime();
        try (var session = ShapeOnnxSession.open(training.network())) {
            System.out.printf(Locale.ROOT, "shapes onnx_load_ms=%.3f%n", (System.nanoTime() - start) / 1e6);
            var first = success(session.predict(reference));
            System.out.printf(Locale.ROOT, "shapes first_ms=%.4f%n", first.latencyNanos() / 1e6);
            benchmark(session, reference, first.value());
            evaluate(training.network(), session, data, output, examples);
        }
        memory("closed");
        writeHistory(training.history(), output);
    }

    private static void evaluate(ShapeNetwork network, ShapeOnnxSession model, List<ShapeCorpus.Sample> data,
                                 Path output, Path examples) throws IOException {
        var neural = new FigureMetrics();
        var baseline = new FigureMetrics();
        var prototypes = ShapeNetwork.prototypes();
        var rows = new StringBuilder("id,family,expected,predicted,baseline,score,latency_ns,parity_error\n");
        double worst = 0;
        double testLoss = 0;
        int labelled = 0;
        int wrong = 0;
        for (var sample : data) {
            float[] features = ShapeNetwork.features(sample.image());
            var value = success(model.predict(features));
            float[] scores = value.value().values();
            float[] java = network.predict(features);
            double error = 0;
            for (int i = 0; i < scores.length; i++) {
                error = Math.max(error, Math.abs(java[i] - scores[i]));
            }
            int predicted = ShapeNetwork.best(scores);
            if (error > PARITY_TOLERANCE || predicted != ShapeNetwork.best(java)) {
                throw new IllegalStateException("ONNX parity mismatch for " + sample.id());
            }
            worst = Math.max(worst, error);
            int reference = ShapeNetwork.baseline(features, prototypes);
            String expected = sample.label().map(Enum::name).orElse("AMBIGUO");
            if (sample.label().isPresent()) {
                int label = sample.label().orElseThrow().ordinal();
                neural.add(label, predicted);
                baseline.add(label, reference);
                testLoss += ShapeNetwork.loss(scores[label]);
                labelled++;
                if (predicted != label) {
                    wrong++;
                }
            }
            String row = String.format(Locale.ROOT, "%s,%d,%s,%s,%s,%.6f,%d,%.9f%n",
                    sample.id(), sample.family(), expected, LABELS[predicted], LABELS[reference],
                    scores[predicted], value.latencyNanos(), error);
            rows.append(row);
            card(sample, expected, LABELS[predicted], LABELS[reference], scores[predicted], examples.resolve(sample.id() + ".png"));
        }
        Files.writeString(output.resolve("predicciones.csv"), rows);
        System.out.printf(Locale.ROOT, "shapes n=%d ambiguous=%d wrong=%d onnx_accuracy=%.6f baseline=%.6f loss=%.6f parity=%.9f%n",
                labelled, data.size() - labelled, wrong, neural.accuracy(), baseline.accuracy(), testLoss / labelled, worst);
        var metrics = new StringBuilder("method,class,precision,recall,f1,accuracy\n");
        var matrix = new StringBuilder("method,expected,CIRCULO,TRIANGULO,CUADRADO\n");
        appendMetrics("onnx", neural, metrics, matrix);
        appendMetrics("baseline", baseline, metrics, matrix);
        Files.writeString(output.resolve("metricas.csv"), metrics);
        Files.writeString(output.resolve("confusion.csv"), matrix);
        summary(neural, baseline, output.resolve("comparacion.png"));
    }

    private static void appendMetrics(String method, FigureMetrics counts, StringBuilder metrics, StringBuilder matrix) {
        for (int label = 0; label < LABELS.length; label++) {
            var stat = counts.stats(label);
            metrics.append(String.format(Locale.ROOT, "%s,%s,%.6f,%.6f,%.6f,%.6f%n", method, LABELS[label],
                    stat.precision(), stat.recall(), stat.f1(), counts.accuracy()));
            int[] row = counts.row(label);
            matrix.append(String.format("%s,%s,%d,%d,%d%n", method, LABELS[label], row[0], row[1], row[2]));
            System.out.printf(Locale.ROOT, "shapes %s %s %s precision=%.6f recall=%.6f f1=%.6f%n",
                    method, LABELS[label], Arrays.toString(row), stat.precision(), stat.recall(), stat.f1());
        }
    }

    private static void writeHistory(List<Epoch> history, Path output) throws IOException {
        var csv = new StringBuilder("epoch,train_loss,validation_loss,train_accuracy,validation_accuracy\n");
        for (var item : history) {
            csv.append(String.format(Locale.ROOT, "%d,%.9f,%.9f,%.9f,%.9f%n", item.index(), item.trainLoss(),
                    item.validationLoss(), item.trainAccuracy(), item.validationAccuracy()));
        }
        Files.writeString(output.resolve("epocas.csv"), csv);
        chart(history, true, output.resolve("perdida.png"));
        chart(history, false, output.resolve("exactitud.png"));
    }

    private static void benchmark(ShapeOnnxSession session, float[] features, Scores expected) {
        long[] measured = new long[100];
        for (int i = -10; i < measured.length; i++) {
            var result = success(session.predict(features));
            if (!expected.equals(result.value())) {
                throw new IllegalStateException("Repeated figure inference changed");
            }
            if (i >= 0) {
                measured[i] = result.latencyNanos();
            }
        }
        Arrays.sort(measured);
        System.out.printf(Locale.ROOT, "shapes warmup=10 samples=100 min_ms=%.4f max_ms=%.4f mean_ms=%.4f median_ms=%.4f p95_ms=%.4f%n",
                measured[0] / 1e6, measured[99] / 1e6, Arrays.stream(measured).average().orElseThrow() / 1e6,
                (measured[49] + measured[50]) / 2e6, measured[94] / 1e6);
        memory("benchmarked");
    }

    private static InferenceResult.Success<Scores> success(InferenceResult<Scores> result) {
        if (result instanceof InferenceResult.Success<Scores> value) {
            return value;
        }
        throw new IllegalStateException("Figure inference failed " + result);
    }

    private static void memory(String phase) {
        long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        var os = ManagementFactory.getOperatingSystemMXBean();
        long process = os instanceof OperatingSystemMXBean extended ? extended.getCommittedVirtualMemorySize() : -1;
        System.out.printf("shapes memory %s heap_bytes=%d committed_bytes=%d%n", phase, heap, process);
    }

    private static void chart(List<Epoch> history, boolean loss, Path path) throws IOException {
        var image = new BufferedImage(740, 390, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            background(g, image, loss ? "Pérdida por época" : "Exactitud por época");
            int left = 63, top = 65, width = 634, height = 250;
            double maximum = loss ? history.stream().mapToDouble(e -> Math.max(e.trainLoss(), e.validationLoss())).max()
                    .orElseThrow() * 1.10 : 1.0;
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            for (int i = 0; i <= 4; i++) {
                int y = top + i * height / 4;
                g.setColor(new Color(66, 86, 109));
                g.drawLine(left, y, left + width, y);
                g.setColor(Color.WHITE);
                g.drawString(String.format(Locale.ROOT, "%.2f", maximum * (4 - i) / 4), 16, y + 4);
            }
            g.drawString("1", left, 335);
            g.drawString(Integer.toString(history.size()), left + width - 19, 335);
            g.drawString("Época", left + width / 2 - 17, 335);
            g.setStroke(new BasicStroke(2.5f));
            for (boolean training : new boolean[] {true, false}) {
                g.setColor(training ? CYAN : ORANGE);
                g.drawString(training ? "Entrenamiento" : "Validación", training ? 63 : 208, 367);
                int prevX = left, prevY = 0;
                for (int i = 0; i < history.size(); i++) {
                    var item = history.get(i);
                    double value = loss ? (training ? item.trainLoss() : item.validationLoss())
                            : (training ? item.trainAccuracy() : item.validationAccuracy());
                    int x = left + i * width / (history.size() - 1);
                    int y = top + height - (int) Math.round(height * value / maximum);
                    if (i > 0) {
                        g.drawLine(prevX, prevY, x, y);
                    }
                    prevX = x;
                    prevY = y;
                }
            }
        } finally {
            g.dispose();
        }
        save(image, path);
    }

    private static void summary(FigureMetrics network, FigureMetrics baseline, Path path) throws IOException {
        var image = new BufferedImage(850, 390, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            background(g, image, "Figuras sintéticas · matrices y comparación");
            int offset = 20;
            for (var comparison : new FigureMetrics[] {network, baseline}) {
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
                g.setColor(offset == 20 ? CYAN : ORANGE);
                g.drawString(String.format(Locale.ROOT, "%s  %.2f %%", offset == 20 ? "Red ONNX" : "Prototipos",
                        comparison.accuracy() * 100), offset, 85);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
                for (int row = 0; row < LABELS.length; row++) {
                    g.setColor(Color.WHITE);
                    g.drawString(LABELS[row].name(), offset, 173 + row * 58);
                    int[] values = comparison.row(row);
                    g.drawString(LABELS[row].name(), offset + 101 + row * 103, 120);
                    for (int col = 0; col < values.length; col++) {
                        g.setColor(row == col ? new Color(25, 104, 120) : new Color(49, 67, 87));
                        g.fillRoundRect(offset + 104 + col * 103, 141 + row * 58, 86, 47, 5, 5);
                        g.setColor(Color.WHITE);
                        g.drawString(Integer.toString(values[col]), offset + 137 + col * 103, 171 + row * 58);
                    }
                }
                offset += 420;
            }
            g.drawString("Filas: referencia · columnas: predicción · 72 imágenes etiquetadas", 20, 358);
        } finally {
            g.dispose();
        }
        save(image, path);
    }

    private static void card(ShapeCorpus.Sample sample, String expected, Figure predicted, Figure baseline,
                             float score, Path path) throws IOException {
        var image = new BufferedImage(570, 220, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            background(g, image, "Figura sintética · " + sample.id());
            g.drawImage(sample.image(), 22, 54, 145, 145, null);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
            g.setColor(Color.WHITE);
            g.drawString("Referencia  " + expected, 199, 78);
            g.drawString("ONNX  " + predicted, 199, 112);
            g.drawString("Prototipos  " + baseline, 199, 146);
            g.drawString(String.format(Locale.ROOT, "Puntuación  %.5f", score), 199, 180);
        } finally {
            g.dispose();
        }
        save(image, path);
    }

    private static void background(Graphics2D g, BufferedImage image, String title) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(23, 33, 48));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        g.drawString(title, 20, 39);
    }

    private static void save(BufferedImage image, Path path) throws IOException {
        if (!ImageIO.write(image, "PNG", path.toFile())) {
            throw new IOException("PNG writer unavailable");
        }
    }
}
