package pe.monitorcampus.dl.desktop;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.lab.EvidenceStore;
import pe.monitorcampus.dl.lab.SyntheticLaboratory;
import pe.monitorcampus.dl.lab.VoskLaboratory;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.voice.VoiceRecognizer;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Component;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.State;

class DesktopVoiceIT {
    @Test
    void recognizesMultipleRegisteredClipsAndRecoversAfterRejectedId() {
        Path root = Path.of(System.getProperty("dl.voice.output")).getParent();
        try (var lab = new SyntheticLaboratory()) {
            assertEquals(State.READY, VoskLaboratory.openCatalog(lab, Path.of(System.getProperty("dl.voice.model")),
                    new EvidenceStore(root)).state());
            var silence = assertInstanceOf(InferenceResult.Success.class, lab.recognizeCommand("16-silencio"));
            assertEquals(VoiceRecognizer.Intent.UNKNOWN, assertInstanceOf(VoiceRecognizer.Recognition.class, silence.value()).intent());
            assertInstanceOf(InferenceResult.Failure.class, lab.recognizeCommand("not-a-fixture"));
            var grades = assertInstanceOf(InferenceResult.Success.class, lab.recognizeCommand("03-notas"));
            assertEquals(VoiceRecognizer.Intent.SHOW_GRADES, assertInstanceOf(VoiceRecognizer.Recognition.class, grades.value()).intent());
            assertEquals(State.CLOSED, lab.unload(Component.VOICE).state());
        }
    }
}
