package pe.monitorcampus.dl.voice;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.lab.EvidenceStore;

/** Reconoce exclusivamente la muestra TTS versionada de D6 en el laboratorio. */
public final class VoskLabSample implements AutoCloseable {
    private static final int SAMPLE_BYTES = 76254;
    private static final String SAMPLE_SHA256 = "85eeb6d2adb90627f49d41275aea4a490dccae76858effb0fce26579e2f92f91";
    private final VoskSpanishRecognizer recognizer;
    private final byte[] sample;

    private VoskLabSample(VoskSpanishRecognizer recognizer, byte[] sample) {
        this.recognizer = recognizer;
        this.sample = sample;
    }

    public static VoskLabSample open(Path model, Path wav) throws IOException {
        byte[] verified;
        try (var input = Files.newInputStream(wav)) {
            verified = input.readNBytes(SAMPLE_BYTES + 1);
        }
        if (verified.length != SAMPLE_BYTES || !SAMPLE_SHA256.equals(sha256(verified))) {
            throw new IOException("Expected the registered D6 synthetic WAV");
        }
        return new VoskLabSample(VoskSpanishRecognizer.open(model), verified);
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by Java", impossible);
        }
    }

    public InferenceResult<VoiceRecognizer.Recognition> recognize() {
        return recognizer.recognizeSample(sample);
    }

    /** Carga el modelo. Cada WAV se verifica contra el catálogo fijo antes de inferir. */
    public static CatalogSession openCatalog(Path model, EvidenceStore evidence) throws IOException {
        return new CatalogSession(VoskSpanishRecognizer.open(model), evidence);
    }

    public static final class CatalogSession implements AutoCloseable {
        private final VoskSpanishRecognizer recognizer;
        private final EvidenceStore evidence;

        private CatalogSession(VoskSpanishRecognizer recognizer, EvidenceStore evidence) {
            this.recognizer = recognizer;
            this.evidence = evidence;
        }

        public InferenceResult<VoiceRecognizer.Recognition> recognize(String id) {
            try {
                return recognizer.recognizeSample(evidence.wav(id));
            } catch (IOException failure) {
                return new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0);
            }
        }

        @Override
        public void close() {
            recognizer.close();
        }
    }

    @Override
    public void close() {
        recognizer.close();
    }
}
