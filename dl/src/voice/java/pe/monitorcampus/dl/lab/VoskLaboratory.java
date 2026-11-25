package pe.monitorcampus.dl.lab;

import java.nio.file.Path;
import pe.monitorcampus.dl.voice.VoskLabSample;

/** Composición de la voz disponible exclusivamente en el perfil voice-cpu. */
public final class VoskLaboratory {
    private VoskLaboratory() {}

    public static SyntheticLaboratory.Status open(SyntheticLaboratory lab, Path model, Path wav) {
        return lab.voice().open(() -> {
            var session = VoskLabSample.open(LabFiles.directory(model), LabFiles.file(wav));
            return new Experiment.Session<>(id -> "01-cursos".equals(id) ? session.recognize()
                    : new pe.monitorcampus.dl.InferenceResult.Failure<>(
                            pe.monitorcampus.dl.InferenceResult.FailureReason.UNAVAILABLE, 0), session);
        });
    }

    public static SyntheticLaboratory.Status openCatalog(SyntheticLaboratory lab, Path model, EvidenceStore evidence) {
        return lab.voice().open(() -> {
            var session = VoskLabSample.openCatalog(LabFiles.directory(model), evidence);
            return new Experiment.Session<>(session::recognize, session);
        });
    }

    public static void main(String[] args) throws java.io.IOException {
        if (args.length != 6) {
            throw new IllegalArgumentException("Expected output, YuNet, YOLOX, figures, Vosk model and synthetic WAV");
        }
        LaboratoryDemo.run(args, lab -> open(lab, Path.of(args[4]), Path.of(args[5])));
    }
}
