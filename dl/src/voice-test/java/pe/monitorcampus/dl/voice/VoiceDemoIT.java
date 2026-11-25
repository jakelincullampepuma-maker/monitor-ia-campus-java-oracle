package pe.monitorcampus.dl.voice;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class VoiceDemoIT {
    @Test
    void runsExplicitVoiceEvaluation() throws IOException {
        VoiceDemo.main(new String[] {System.getProperty("dl.voice.model"), System.getProperty("dl.voice.output")});
    }
}
