package pe.monitorcampus.dl.voice;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pe.monitorcampus.dl.voice.VoiceRecognizer.Intent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SpanishVoiceTest {
    @TempDir
    Path temp;

    @Test
    void normalizesSpanishAndMapsAllSixIntents() {
        assertEquals("ver mi horario", SpanishCommands.normalize("  ¡VÉR  mi HORÁRIO! "));
        assertEquals(Intent.SHOW_COURSES, SpanishCommands.interpret("Ver mis cursos"));
        assertEquals(Intent.SHOW_GRADES, SpanishCommands.interpret("Consultar mis notas"));
        assertEquals(Intent.SHOW_SCHEDULE, SpanishCommands.interpret("mostrar mi horario"));
        assertEquals(Intent.SHOW_ATTENDANCE, SpanishCommands.interpret("ver mi asistencia"));
        assertEquals(Intent.SHOW_RECOMMENDATIONS, SpanishCommands.interpret("mostrar recomendaciones"));
        assertEquals(Intent.HELP, SpanishCommands.interpret("necesito ayuda"));
    }

    @Test
    void rejectsPartialMixedUnknownAndMissingTranscripts() {
        for (String phrase : new String[] {"mostrar mis", "ver mis cursos y ver mis notas",
                "[unk] ver mis cursos", "encender la luz", ""}) {
            assertEquals(Intent.UNKNOWN, SpanishCommands.interpret(phrase));
        }
        assertThrows(NullPointerException.class, () -> SpanishCommands.interpret(null));
    }

    @Test
    void resamplesLocalPcmTo16K() throws IOException {
        var sample = WavAudio.read(wav("valid.wav", 22050, 1, 1));
        assertEquals(1.0, sample.seconds());
        assertEquals(32000, sample.pcm().length, 64);
    }

    @Test
    void rejectsMissingBadStereoLongAndTruncatedFiles() throws IOException {
        assertThrows(IOException.class, () -> WavAudio.read(temp.resolve("missing.wav")));
        assertThrows(IOException.class, () -> WavAudio.read(Files.writeString(temp.resolve("bad.wav"), "not a WAV")));
        assertThrows(IOException.class, () -> WavAudio.read(wav("stereo.wav", 16000, 2, 1)));
        assertThrows(IOException.class, () -> WavAudio.read(wav("long.wav", 16000, 1, 11)));
        Path truncated = wav("truncated.wav", 16000, 1, 2);
        byte[] full = Files.readAllBytes(truncated);
        Files.write(truncated, java.util.Arrays.copyOf(full, 1000));
        assertThrows(IOException.class, () -> WavAudio.read(truncated));
    }

    @Test
    void countsWordSubstitutionsInsertionsAndDeletions() {
        assertEquals(0, VoiceMetrics.wordEdits(VoiceMetrics.words("¡HÓLA!"), VoiceMetrics.words("hola")));
        assertEquals(2, VoiceMetrics.wordEdits(VoiceMetrics.words("ver mi horario"), VoiceMetrics.words("mirar horario")));
        assertEquals(2, VoiceMetrics.wordEdits(VoiceMetrics.words(""), VoiceMetrics.words("ver cursos")));
    }

    private Path wav(String name, int rate, int channels, int seconds) throws IOException {
        Path path = temp.resolve(name);
        var format = new AudioFormat(rate, 16, channels, true, false);
        var data = new byte[seconds * rate * channels * 2];
        try (var stream = new AudioInputStream(new ByteArrayInputStream(data), format, seconds * rate)) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, path.toFile());
        }
        return path;
    }
}
