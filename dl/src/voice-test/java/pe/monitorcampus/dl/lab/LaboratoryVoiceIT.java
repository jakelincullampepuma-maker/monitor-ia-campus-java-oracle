package pe.monitorcampus.dl.lab;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.voice.VoiceRecognizer;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

class LaboratoryVoiceIT {
    @TempDir
    Path temp;

    @Test
    void runsVoskAndJnaOnTheRegisteredWav() {
        try (var lab = new SyntheticLaboratory()) {
            var status = VoskLaboratory.open(lab, model(), Path.of(System.getProperty("dl.lab.wav")));
            assertEquals(State.READY, status.state());
            assertFalse(status.availability().activated());
            var outcome = assertInstanceOf(InferenceResult.Success.class, lab.recognizeCommand());
            assertEquals(VoiceRecognizer.Intent.SHOW_COURSES,
                    assertInstanceOf(VoiceRecognizer.Recognition.class, outcome.value()).intent());
            assertEquals(State.CLOSED, lab.unload(Component.VOICE).state());
            assertInstanceOf(InferenceResult.Failure.class, lab.recognizeCommand());
        }
    }

    @Test
    void refusesUnregisteredWavAndInvalidVoskInventory() throws Exception {
        try (var lab = new SyntheticLaboratory()) {
            Path unregistered = Files.write(temp.resolve("sample.wav"), new byte[76254]);
            assertEquals(Issue.INVALID_RESOURCE, VoskLaboratory.open(lab, model(), unregistered).issue());
            assertEquals(Issue.INVALID_RESOURCE,
                    VoskLaboratory.open(lab, temp, Path.of(System.getProperty("dl.lab.wav"))).issue());
        }
    }

    private static Path model() {
        return Path.of(System.getProperty("dl.voice.model"));
    }
}
