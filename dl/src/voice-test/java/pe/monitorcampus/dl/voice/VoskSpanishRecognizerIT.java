package pe.monitorcampus.dl.voice;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.voice.VoiceRecognizer.Intent;
import pe.monitorcampus.dl.voice.VoiceRecognizer.Recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VoskSpanishRecognizerIT {
    @TempDir
    Path temp;

    @Test
    void rejectsMissingAndInvalidModelBeforeOpeningNativeSession() {
        assertThrows(IOException.class, () -> VoskSpanishRecognizer.open(temp.resolve("missing")));
        assertThrows(IOException.class, () -> VoskSpanishRecognizer.open(temp));
    }

    @Test
    void recognizesRealSynthesizedSpeechAndAbstainsOnSilenceAcrossReopen() throws IOException {
        Path model = Path.of(System.getProperty("dl.voice.model"));
        Path audio = Path.of(System.getProperty("dl.voice.output")).resolve("wav");
        Path command = audio.resolve("01-cursos.wav");
        var session = VoskSpanishRecognizer.open(model);
        try (session) {
            var spoken = recognition(session.recognize(command));
            assertEquals("mostrar mis cursos", spoken.normalized());
            assertEquals(Intent.SHOW_COURSES, spoken.intent());
            assertEquals(Intent.UNKNOWN, recognition(session.recognize(audio.resolve("16-silencio.wav"))).intent());
            assertEquals(InferenceResult.FailureReason.INFERENCE_ERROR,
                    assertInstanceOf(InferenceResult.Failure.class, session.recognize(temp.resolve("bad.wav"))).reason());
        }
        session.close();
        assertEquals(new InferenceResult.Failure<Recognition>(InferenceResult.FailureReason.UNAVAILABLE, 0),
                session.recognize(command));
        try (var reopened = VoskSpanishRecognizer.open(model)) {
            assertEquals(Intent.SHOW_COURSES, recognition(reopened.recognize(command)).intent());
        }
    }

    private static Recognition recognition(InferenceResult<Recognition> result) {
        assertInstanceOf(InferenceResult.Success.class, result);
        return ((InferenceResult.Success<Recognition>) result).value();
    }
}
