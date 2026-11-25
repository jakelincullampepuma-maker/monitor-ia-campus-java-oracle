package pe.monitorcampus.dl.lab;

import java.nio.file.Path;
import pe.monitorcampus.dl.voice.VoskLabSample;

/** Composición de la voz disponible exclusivamente en el perfil voice-cpu. */
public final class VoskLaboratory {
    private VoskLaboratory() {}

    public static SyntheticLaboratory.Status open(SyntheticLaboratory lab, Path model, Path wav) {
        return lab.voice().open(() -> {
            var session = VoskLabSample.open(LabFiles.directory(model), LabFiles.file(wav));
            return new Experiment.Session<>(ignored -> session.recognize(), session);
        });
    }

    public static void main(String[] args) throws java.io.IOException {
        if (args.length != 6) {
            throw new IllegalArgumentException("Expected output, YuNet, YOLOX, figures, Vosk model and synthetic WAV");
        }
        LaboratoryDemo.run(args, lab -> open(lab, Path.of(args[4]), Path.of(args[5])));
    }
}
