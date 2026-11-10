package pe.monitorcampus.contracts;
public final class ApiStatus {
    private final String project;
    private final String stage;
    private final boolean academicEnabled;
    private final boolean biometricsEnabled;
    private final boolean modelsEnabled;
    public ApiStatus(String project, String stage, boolean academicEnabled, boolean biometricsEnabled, boolean modelsEnabled) {
        this.project = project; this.stage = stage; this.academicEnabled = academicEnabled;
        this.biometricsEnabled = biometricsEnabled; this.modelsEnabled = modelsEnabled;
    }
    public String getProject() { return project; }
    public String getStage() { return stage; }
    public boolean isAcademicEnabled() { return academicEnabled; }
    public boolean isBiometricsEnabled() { return biometricsEnabled; }
    public boolean isModelsEnabled() { return modelsEnabled; }
}
