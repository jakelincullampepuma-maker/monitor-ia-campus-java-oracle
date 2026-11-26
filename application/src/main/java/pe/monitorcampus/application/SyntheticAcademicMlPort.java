package pe.monitorcampus.application;

/** Laboratory-only integration. Inputs select I2 synthetic fixtures, never academic identities. */
public interface SyntheticAcademicMlPort extends AutoCloseable {
    ModelAvailability availability();
    void prepareSyntheticExperiment();
    Prediction predictSyntheticTestSample(int sampleIndex);
    record Prediction(String version, String state, double futureGrade, String classification,
                      int cluster, boolean teacherReview, double distance, String explanation) {}
    @Override void close();
}
