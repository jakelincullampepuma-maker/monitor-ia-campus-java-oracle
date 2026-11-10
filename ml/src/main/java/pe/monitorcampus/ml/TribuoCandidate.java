package pe.monitorcampus.ml;
import org.tribuo.Model;
import pe.monitorcampus.application.ModelAvailability;
public final class TribuoCandidate {
    private final Model<?> model;
    public TribuoCandidate(Model<?> model) { this.model = java.util.Objects.requireNonNull(model); }
    public String description() { return model.getName(); }
    public ModelAvailability availability() { return new ModelAvailability("ml", ModelAvailability.State.EXPERIMENTAL, false); }
}
