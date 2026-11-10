package pe.monitorcampus.dl;
import ai.djl.Model;
import pe.monitorcampus.application.ModelAvailability;
// An externally evaluated candidate only. No engine, native library or weights are loaded here.
public final class DjlCandidate {
    private final Model model;
    public DjlCandidate(Model model) { this.model=java.util.Objects.requireNonNull(model); }
    public String description() { return model.getName(); }
    public ModelAvailability availability() { return new ModelAvailability("dl", ModelAvailability.State.EXPERIMENTAL, false); }
}
