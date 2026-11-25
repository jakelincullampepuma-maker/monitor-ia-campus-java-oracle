package pe.monitorcampus.dl.desktop;

import com.sun.management.OperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.Supplier;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.lab.EvidenceStore;
import pe.monitorcampus.dl.lab.SyntheticLaboratory;
import pe.monitorcampus.dl.lab.VoskLaboratory;

import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

public final class StabilityRun {
    private StabilityRun() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Indique configuración y directorio de salida");
        }
        var config = DesktopConfig.read(Path.of(args[0]));
        Path output = Files.createDirectories(Path.of(args[1]));
        var memory = new ArrayList<String>();
        var summary = new ArrayList<String>();
        memory.add("timestamp_utc,component,cycle,completed,stage,heap_used_bytes,virtual_committed_bytes");
        summary.add("component,cycles,inferences,min_ms,median_ms,p95_ms,max_ms");
        try (var lab = new SyntheticLaboratory()) {
            if (lab.openYuNet(null).state() != State.UNAVAILABLE) {
                throw new IllegalStateException("La configuración inválida debía indicar indisponibilidad");
            }
            measure(lab, Component.YUNET, 80, () -> lab.openYuNet(config.yuNet()),
                    () -> lab.detectFaces("01-rostro"), summary, memory);
            measure(lab, Component.EMOSCAN, 80, lab::prepareEmoScan,
                    () -> lab.classifyExpression("200-smile-0"), summary, memory);
            measure(lab, Component.YOLOX_S, 40, () -> lab.openYoloX(config.yolo(), config.threshold()),
                    () -> lab.detectObjects("01-botella"), summary, memory);
            measure(lab, Component.VOICE, 80, () -> VoskLaboratory.openCatalog(lab, config.voice(), new EvidenceStore(config.evidence())),
                    () -> lab.recognizeCommand("01-cursos"), summary, memory);
            measure(lab, Component.FIGURES, 80, () -> lab.openFigures(config.figures()),
                    () -> lab.classifyFigure("200-CIRCULO-0"), summary, memory);
        }
        Files.write(output.resolve("estabilidad.csv"), summary);
        Files.write(output.resolve("memoria-jvm.csv"), memory);
    }

    private static void measure(SyntheticLaboratory lab, Component component, int perCycle, Supplier<Status> opener,
                                Supplier<InferenceResult<?>> infer, ArrayList<String> summary, ArrayList<String> memory) {
        int cycles = 3;
        long[] elapsed = new long[perCycle * cycles];
        Object reference = null;
        for (int cycle = 1; cycle <= cycles; cycle++) {
            memory(memory, component, cycle, 0, "before_open");
            if (opener.get().state() != State.READY) {
                throw new IllegalStateException("Componente indisponible durante la prueba: " + component);
            }
            memory(memory, component, cycle, 0, "after_open");
            for (int sample = 1; sample <= perCycle; sample++) {
                if (!(infer.get() instanceof InferenceResult.Success<?> result)) {
                    throw new IllegalStateException("Inferencia fallida durante la prueba: " + component);
                }
                if (reference == null) {
                    reference = result.value();
                }
                if (!reference.equals(result.value())) {
                    throw new IllegalStateException("Resultado cambió en una muestra fija: " + component);
                }
                elapsed[(cycle - 1) * perCycle + sample - 1] = result.latencyNanos();
                if (sample == 1 || sample == perCycle / 2 || sample == perCycle) {
                    memory(memory, component, cycle, sample, "inference");
                }
            }
            var closed = lab.unload(component);
            if (closed.state() != State.CLOSED || closed.issue() != Issue.NONE
                    || !(infer.get() instanceof InferenceResult.Failure<?>)) {
                throw new IllegalStateException("Cierre inválido durante la prueba: " + component);
            }
            memory(memory, component, cycle, perCycle, "after_close");
        }
        Arrays.sort(elapsed);
        double median = (elapsed[elapsed.length / 2 - 1] + elapsed[elapsed.length / 2]) / 2e6;
        String row = String.format(Locale.ROOT, "%s,%d,%d,%.4f,%.4f,%.4f,%.4f", component, cycles, elapsed.length,
                elapsed[0] / 1e6, median, elapsed[(int) Math.ceil(elapsed.length * 0.95) - 1] / 1e6, elapsed[elapsed.length - 1] / 1e6);
        summary.add(row);
        System.out.println(row);
    }

    private static void memory(ArrayList<String> rows, Component component, int cycle, int completed, String stage) {
        long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        long committed = ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getCommittedVirtualMemorySize();
        rows.add("%s,%s,%d,%d,%s,%d,%d".formatted(Instant.now(), component, cycle, completed, stage, heap, committed));
    }
}
