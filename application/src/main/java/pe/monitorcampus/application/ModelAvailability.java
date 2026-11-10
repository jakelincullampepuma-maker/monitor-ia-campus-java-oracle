package pe.monitorcampus.application;
public record ModelAvailability(String module, State state, boolean activated) {
    public enum State { PENDING, EXPERIMENTAL, VALIDATED }
    public ModelAvailability {
        if (activated) throw new IllegalArgumentException("Model activation is outside this preparation scope");
    }
    public static ModelAvailability pending(String module) { return new ModelAvailability(module, State.PENDING, false); }
}
