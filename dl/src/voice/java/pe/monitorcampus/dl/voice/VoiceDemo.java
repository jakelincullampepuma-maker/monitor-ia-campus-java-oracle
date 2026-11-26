package pe.monitorcampus.dl.voice;

import com.sun.management.OperatingSystemMXBean;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import javax.imageio.ImageIO;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.voice.VoiceRecognizer.Intent;
import pe.monitorcampus.dl.voice.VoiceRecognizer.Recognition;

public final class VoiceDemo {
    private VoiceDemo() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Provide the Spanish Vosk model and generated fixture directory");
        }
        Path folder = Path.of(args[1]);
        Path cards = Files.createDirectories(folder.resolve("tarjetas"));
        var refs = Files.readAllLines(folder.resolve("referencias.csv")).stream().skip(1)
                .map(line -> line.substring(1, line.length() - 1).split("\",\"", -1))
                .filter(row -> row[0].equals("test")).toList();
        if (refs.isEmpty() || refs.stream().anyMatch(row -> row.length != 6 || !row[1].matches("[a-z0-9-]+"))) {
            throw new IOException("Empty or malformed synthetic voice test set");
        }
        int[][] matrix = new int[Intent.values().length][Intent.values().length];
        var csv = new StringBuilder("id,reference,transcript,expected,observed,duration_s,latency_ms,rtf,status,word_edits,reference_words\n");
        memory("before");
        long start = System.nanoTime();
        try (var model = VoskSpanishRecognizer.open(Path.of(args[0]))) {
            System.out.printf(Locale.ROOT, "voice load_ms=%.3f%n", (System.nanoTime() - start) / 1e6);
            memory("loaded");
            Path firstPath = folder.resolve("wav").resolve(refs.getFirst()[1] + ".wav");
            var first = success(model.recognize(firstPath));
            System.out.printf(Locale.ROOT, "voice first_ms=%.3f first_duration_s=%.4f%n",
                    first.latencyNanos() / 1e6, first.value().audioSeconds());
            benchmark(model, firstPath, first.value());
            int edits = 0, words = 0, correct = 0, incorrect = 0, abstained = 0, falseActivations = 0;
            double duration = 0, elapsed = 0;
            for (var row : refs) {
                var result = success(model.recognize(folder.resolve("wav").resolve(row[1] + ".wav")));
                var recognized = result.value();
                Intent expected = Intent.valueOf(row[3]);
                matrix[expected.ordinal()][recognized.intent().ordinal()]++;
                boolean unknown = recognized.intent() == Intent.UNKNOWN;
                String status = unknown ? "ABSTENCION" : expected == recognized.intent() ? "CORRECTO" : "INCORRECTO";
                if (unknown) {
                    abstained++;
                } else if (expected == Intent.UNKNOWN) {
                    falseActivations++;
                } else if (expected == recognized.intent()) {
                    correct++;
                } else {
                    incorrect++;
                }
                var refWords = VoiceMetrics.words(row[2]);
                int edit = refWords.length == 0 ? 0 : VoiceMetrics.wordEdits(refWords, VoiceMetrics.words(recognized.transcript()));
                edits += edit;
                words += refWords.length;
                duration += recognized.audioSeconds();
                elapsed += result.latencyNanos() / 1e9;
                double rtf = result.latencyNanos() / 1e9 / recognized.audioSeconds();
                csv.append(String.format(Locale.ROOT, "%s,%s,%s,%s,%s,%.6f,%.3f,%.5f,%s,%d,%d%n",
                        row[1], quote(row[2]), quote(recognized.transcript()), expected, recognized.intent(),
                        recognized.audioSeconds(), result.latencyNanos() / 1e6, rtf, status, edit, refWords.length));
                card(cards.resolve(row[1] + ".png"), row[1], row[2], expected, result, status);
            }
            Files.writeString(folder.resolve("resultados.csv"), csv);
            var table = new StringBuilder("expected,").append(String.join(",", Arrays.stream(Intent.values()).map(Enum::name).toList())).append('\n');
            for (Intent intent : Intent.values()) {
                table.append(intent);
                for (int count : matrix[intent.ordinal()]) {
                    table.append(',').append(count);
                }
                table.append('\n');
                System.out.printf("voice matrix %s %s%n", intent, Arrays.toString(matrix[intent.ordinal()]));
            }
            Files.writeString(folder.resolve("confusion.csv"), table);
            System.out.printf(Locale.ROOT,
                    "voice metrics n=%d correct_commands=%d incorrect_intents=%d abstentions=%d false_activations=%d wer=%d/%d duration_s=%.5f rtf=%.6f%n",
                    refs.size(), correct, incorrect, abstained, falseActivations, edits, words, duration, elapsed / duration);
        }
        memory("closed");
    }

    private static void benchmark(VoiceRecognizer model, Path audio, Recognition expected) {
        long[] times = new long[100];
        for (int i = -10; i < times.length; i++) {
            var value = success(model.recognize(audio));
            if (!expected.equals(value.value())) {
                throw new IllegalStateException("Repeated voice inference changed");
            }
            if (i >= 0) {
                times[i] = value.latencyNanos();
            }
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT, "voice warmup=10 samples=100 min_ms=%.3f max_ms=%.3f mean_ms=%.3f median_ms=%.3f p95_ms=%.3f%n",
                times[0] / 1e6, times[99] / 1e6, Arrays.stream(times).average().orElseThrow() / 1e6,
                (times[49] + times[50]) / 2e6, times[94] / 1e6);
        memory("benchmarked");
    }

    private static void memory(String phase) {
        long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        var os = ManagementFactory.getOperatingSystemMXBean();
        long process = os instanceof OperatingSystemMXBean extended ? extended.getCommittedVirtualMemorySize() : -1;
        System.out.printf("voice memory %s heap_bytes=%d committed_bytes=%d%n", phase, heap, process);
    }

    private static InferenceResult.Success<Recognition> success(InferenceResult<Recognition> result) {
        if (result instanceof InferenceResult.Success<Recognition> value) {
            return value;
        }
        throw new IllegalStateException("Voice inference failure " + result);
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static void card(Path path, String id, String reference, Intent expected,
                             InferenceResult.Success<Recognition> result, String status) throws IOException {
        var image = new BufferedImage(850, 235, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(new Color(22, 31, 45));
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
            g.setColor(new Color(127, 209, 226));
            g.drawString("Voz sintética · " + id, 22, 35);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
            g.drawString("Referencia  " + reference, 22, 76);
            g.drawString("Transcripción  " + result.value().transcript(), 22, 109);
            g.drawString("Intención  " + expected + " → " + result.value().intent(), 22, 142);
            g.drawString(String.format(Locale.ROOT, "%s · %.2f ms · %.2f s de audio", status, result.latencyNanos() / 1e6,
                    result.value().audioSeconds()), 22, 193);
        } finally {
            g.dispose();
        }
        if (!ImageIO.write(image, "PNG", path.toFile())) {
            throw new IOException("PNG writer unavailable");
        }
    }
}
