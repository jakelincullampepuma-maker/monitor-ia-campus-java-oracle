package pe.monitorcampus.dl.voice;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import org.vosk.Model;
import org.vosk.Recognizer;
import pe.monitorcampus.dl.InferenceResult;

/** Sesión explícita de Vosk para el modelo español pequeño verificado. */
public final class VoskSpanishRecognizer implements VoiceRecognizer {
    private static final Map<String, String> MODEL_FILES = Map.ofEntries(
            Map.entry("README", "94132A6F5334701D8C0B4D25EF6890F74972909D8824C6C5974C41BCA0542D88"),
            Map.entry("am/final.mdl", "FF9508E4DB01D2E2375DA3887973F94EF8057EE85411F4CB10A5C174CE7A4425"),
            Map.entry("conf/mfcc.conf", "E3C6CAE9FAA5DA8A5A952CEDE8729AF15166F325BB512789EC1AD6C0FD99E97F"),
            Map.entry("conf/model.conf", "330C1B50575D0C1C0402276C9CDC7A589EBD04DE5D3DE17695DD7E6DB701DA54"),
            Map.entry("graph/disambig_tid.int", "DE29A2E1AE927C7207D93E93687E25242F7DCDCC9D7246B092364427ACA54C24"),
            Map.entry("graph/Gr.fst", "0DDC8AACBC80B2E8D470060A429EB26706B2AE1D32615A499BEFD60CC86A0304"),
            Map.entry("graph/HCLr.fst", "CE42FBA42B99076F16BFE2892C3CAB0936FB7409EDBA95C545BE81C74F2F59E5"),
            Map.entry("graph/phones/word_boundary.int", "581390C44961AF08D79AFC2B36AC41289B219810C85C049DDF5C6DE0442EA92A"),
            Map.entry("ivector/final.dubm", "71B6830AE8CBEF8764CCC9A6C65943A0E80F28B32982AE4E32F2D1FF15FADF14"),
            Map.entry("ivector/final.ie", "601057024FC8292ED8C8BD82686F254C390868024B20C4978DFC37D82529BA05"),
            Map.entry("ivector/final.mat", "81A445F1589DE2251562879EFD0CA55D2954D937D4AE5F653AA3F11E6FDEA5EF"),
            Map.entry("ivector/global_cmvn.stats", "489E52A6F34FDF3DAC2293784E6E096803C5B5387FE8AD9FBDCD03A65BE8917C"),
            Map.entry("ivector/online_cmvn.conf", "A2F3571754B64297CB7EFB2E7CA3DF61995C5A45FCBB97188F90613552BB2DFE"),
            Map.entry("ivector/splice.conf", "9F0C5F7C82D18EAF25D8BCE470EFA9F7741F88411FE428774BC0A9BB69A24756"));

    private final Model model;
    private final String grammar;
    private boolean open = true;

    private VoskSpanishRecognizer(Model model, String grammar) {
        this.model = model;
        this.grammar = grammar;
    }

    public static VoskSpanishRecognizer open(Path directory) throws IOException {
        Path root = Objects.requireNonNull(directory, "model").toRealPath();
        try (var paths = Files.walk(root, 4)) {
            var entries = paths.limit(33).toList();
            var actual = entries.stream().filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .map(path -> root.relativize(path).toString().replace('\\', '/')).toList();
            if (entries.size() > 32 || entries.stream().anyMatch(Files::isSymbolicLink)
                    || actual.size() != MODEL_FILES.size() || !MODEL_FILES.keySet().containsAll(actual)) {
                throw new IOException("Unexpected Vosk model file inventory");
            }
        }
        long remainingBytes = 96L * 1024 * 1024;
        for (var entry : MODEL_FILES.entrySet()) {
            Path path = root.resolve(entry.getKey());
            long size = Files.size(path);
            if (!path.toRealPath().startsWith(root) || size > remainingBytes
                    || !digest(path, size).equals(entry.getValue())) {
                throw new IOException("Invalid Vosk model integrity for " + entry.getKey());
            }
            remainingBytes -= size;
        }
        var phrases = new ArrayList<>(SpanishCommands.vocabulary());
        phrases.add("[unk]");
        String grammar = new Gson().toJson(phrases);
        try {
            return new VoskSpanishRecognizer(new Model(root.toString()), grammar);
        } catch (RuntimeException | LinkageError failure) {
            throw new IOException("Vosk CPU engine or model could not be opened", failure);
        }
    }

    private static String digest(Path path, long size) throws IOException {
        try (var input = Files.newInputStream(path)) {
            var hash = MessageDigest.getInstance("SHA-256");
            byte[] block = new byte[64 * 1024];
            int read;
            while ((read = input.read(block)) != -1) {
                size -= read;
                if (size < 0) {
                    throw new IOException("Vosk model changed during verification");
                }
                hash.update(block, 0, read);
            }
            if (size != 0) {
                throw new IOException("Vosk model changed during verification");
            }
            return HexFormat.of().withUpperCase().formatHex(hash.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by Java", impossible);
        }
    }

    @Override
    public synchronized InferenceResult<Recognition> recognize(Path wav) {
        Objects.requireNonNull(wav, "wav");
        return recognize(() -> WavAudio.read(wav));
    }

    synchronized InferenceResult<Recognition> recognizeSample(byte[] wav) {
        return recognize(() -> WavAudio.read(wav));
    }

    private InferenceResult<Recognition> recognize(ClipReader reader) {
        if (!open) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0);
        }
        long start = System.nanoTime();
        try {
            var clip = reader.read();
            var parts = new ArrayList<String>();
            try (var recognizer = new Recognizer(model, WavAudio.SAMPLE_RATE, grammar)) {
                // Cada instancia procesa un archivo completo y conserva todos sus segmentos.
                byte[] buffer = new byte[4096];
                for (int startAt = 0; startAt < clip.pcm().length; startAt += buffer.length) {
                    int size = Math.min(buffer.length, clip.pcm().length - startAt);
                    System.arraycopy(clip.pcm(), startAt, buffer, 0, size);
                    if (recognizer.acceptWaveForm(buffer, size)) {
                        addText(parts, recognizer.getResult());
                    }
                }
                addText(parts, recognizer.getFinalResult());
            }
            String transcript = String.join(" ", parts);
            var value = new Recognition(transcript, SpanishCommands.normalize(transcript),
                    SpanishCommands.interpret(transcript), clip.seconds());
            return new InferenceResult.Success<>(value, System.nanoTime() - start);
        } catch (IOException | RuntimeException | LinkageError failure) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.INFERENCE_ERROR,
                    System.nanoTime() - start);
        }
    }

    @FunctionalInterface
    private interface ClipReader {
        WavAudio.Clip read() throws IOException;
    }

    private static void addText(ArrayList<String> parts, String result) {
        String text = JsonParser.parseString(result).getAsJsonObject().get("text").getAsString().strip();
        if (!text.isEmpty()) {
            parts.add(text);
        }
    }

    @Override
    public synchronized void close() {
        if (open) {
            open = false;
            model.close();
        }
    }
}
