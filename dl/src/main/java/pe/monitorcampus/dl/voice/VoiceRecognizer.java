package pe.monitorcampus.dl.voice;

import java.nio.file.Path;
import pe.monitorcampus.dl.InferenceResult;

/** Reconoce intentos de comandos desde archivos de ensayo locales. */
public interface VoiceRecognizer extends AutoCloseable {
    InferenceResult<Recognition> recognize(Path wav);

    @Override
    void close();

    enum Intent {
        SHOW_COURSES, SHOW_GRADES, SHOW_SCHEDULE, SHOW_ATTENDANCE, SHOW_RECOMMENDATIONS, HELP, UNKNOWN
    }

    record Recognition(String transcript, String normalized, Intent intent, double audioSeconds) {}
}
