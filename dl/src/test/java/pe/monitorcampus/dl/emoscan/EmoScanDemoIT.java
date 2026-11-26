package pe.monitorcampus.dl.emoscan;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class EmoScanDemoIT {
    @Test
    void runsTheExplicitEvaluation() throws IOException {
        String output = System.getProperty("dl.emoscan.output");
        if (output == null || output.isBlank()) {
            throw new IllegalArgumentException("Set dl.emoscan.output");
        }
        EmoScanDemo.main(new String[] {output});
    }
}
