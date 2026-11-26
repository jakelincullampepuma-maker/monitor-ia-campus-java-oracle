package pe.monitorcampus.dl.desktop;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Arrays;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pe.monitorcampus.dl.lab.EvidenceStore;
import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.dl.desktop.Presentation.Mode;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Component;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.State;

class DesktopLaboratoryTest {
    @TempDir
    Path temp;

    @Test
    void resolvesRelativeSettingsAndRestrictsVisibleCatalogInOrder() throws IOException {
        var file = Files.writeString(temp.resolve("lab.properties"), """
                model.yunet=files/model.onnx
                evidence.dir=../outputs
                yolox.threshold=0.35
                samples.YUNET=04-parcial,01-rostro
                """);
        var config = DesktopConfig.read(file);
        assertEquals(temp.resolve("files/model.onnx"), config.yuNet());
        assertEquals(temp.resolve("../outputs").normalize(), config.evidence());
        assertEquals(0.35, config.threshold());
        assertEquals(List.of("04-parcial", "01-rostro"), config.samples().get(Component.YUNET).stream()
                .map(Catalog.Sample::id).toList());
        assertEquals(17, config.samples().get(Component.VOICE).size());
    }

    @Test
    void rejectsUnsafeInvalidAndOversizedSettings() throws IOException {
        for (String settings : List.of("model.other=abc", "yolox.threshold=NaN", "samples.VOICE=../private",
                "samples.VOICE=13-desconocido,13-desconocido", "samples.YUNET=")) {
            var path = Files.writeString(temp.resolve("invalid.properties"), settings);
            assertThrows(IllegalArgumentException.class, () -> DesktopConfig.read(path));
        }
        var huge = Files.writeString(temp.resolve("huge.properties"), " ".repeat(16_385));
        assertThrows(IOException.class, () -> DesktopConfig.read(huge));
    }

    @Test
    void liveAndHistoricalFailuresAreExplicitAndIndependent() throws IOException {
        try (var service = new DesktopService(DesktopConfig.read(null), null)) {
            assertTrue(service.statuses().stream().allMatch(status -> status.state() == State.NOT_LOADED));
            var sample = Catalog.configured(Component.YUNET, null).getFirst();
            var live = service.run(Mode.LIVE, Component.YUNET, sample);
            var history = service.run(Mode.HISTORY, Component.YUNET, sample);
            assertEquals(Mode.LIVE, live.mode());
            assertEquals(Mode.HISTORY, history.mode());
            assertTrue(live.message().contains("carga explícita"));
            assertTrue(history.message().contains("inventario"));
            assertNull(live.annotated());
            assertNull(history.annotated());
            assertTrue(live.rows().isEmpty());
            assertFalse(service.voiceProfile());
        }
    }

    @Test
    void sourceOfRealEmoScanResultIsLiveWithoutLocalEvidence() throws IOException {
        try (var service = new DesktopService(DesktopConfig.read(null), null)) {
            assertEquals(State.READY, service.open(Component.EMOSCAN).state());
            var first = Catalog.configured(Component.EMOSCAN, null).getFirst();
            var result = service.run(Mode.LIVE, Component.EMOSCAN, first);
            assertEquals(Mode.LIVE, result.mode());
            assertNotNull(result.original());
            assertTrue(result.rows().stream().anyMatch(row -> row.field().equals("Predicción") && row.value().equals("Sonrisa")));
            assertTrue(result.rows().stream().anyMatch(row -> row.field().equals("Latencia del motor")));
            assertEquals(State.CLOSED, service.unload(Component.EMOSCAN).state());
        }
    }

    @Test
    void acceptsOnlyInventoryWavAndRejectsTamperingAndTraversal() throws IOException {
        var root = Files.createDirectories(temp.resolve("fase06-voz/wav"));
        var exact = Arrays.copyOf(HexFormat.of().parseHex(
                "52494646247D000057415645666D74201000000001000100803E0000007D00000200100064617461007D0000"), 32_044);
        var file = Files.write(root.resolve("16-silencio.wav"), exact);
        var store = new EvidenceStore(temp);
        assertArrayEquals(exact, store.wav("16-silencio"));
        exact[50] = 1;
        Files.write(file, exact);
        assertThrows(IOException.class, () -> store.wav("16-silencio"));
        assertThrows(IOException.class, () -> store.wav("../private"));
        assertThrows(IOException.class, () -> store.csv("../configuration.csv"));
        assertThrows(IOException.class, () -> store.png("fase06-voz/wav/16-silencio.wav"));
    }

    @Test
    void controlsPreventConcurrentWorkAndDeferClosure() {
        var task = new TaskState();
        assertTrue(task.start());
        assertFalse(task.start());
        assertEquals(TaskState.Close.DEFER, task.requestClose());
        assertTrue(task.complete());
        assertFalse(task.start());
        assertEquals(TaskState.Close.ALREADY, task.requestClose());
        assertEquals(TaskState.Close.START, new TaskState().requestClose());
    }

    @Test
    void metricsAndSelectorsExposeReadableHeadlessSwingComponents() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(MetricPanels.overview().getComponentCount() >= 5);
            assertTrue(MetricPanels.context(Component.EMOSCAN).getComponentCount() >= 4);
            var selector = new javax.swing.JComboBox<>(Catalog.configured(Component.YOLOX_S, null).toArray(Catalog.Sample[]::new));
            selector.setSelectedIndex(6);
            assertEquals("07-objetos-pequenos", ((Catalog.Sample) selector.getSelectedItem()).id());
            assertEquals("Evidencia histórica", Mode.HISTORY.toString());
        });
    }

    @Test
    void readsQuotedCsvWithoutDroppingEmptyReferences() {
        assertEquals(List.of("sample", "a, b", "", "say \"hi\""), History.csvLine("sample,\"a, b\",,\"say \"\"hi\"\"\""));
        assertThrows(IllegalArgumentException.class, () -> History.csvLine("sample,\"truncated"));
    }

    @Test
    void indicatorsKeepZeroDetectionsAndOmitMissingConfidence() {
        var report = new Presentation.Result(Mode.LIVE, Component.YUNET, "Control", "",
                List.of(new Presentation.Row("Detecciones", "0"),
                        new Presentation.Row("Latencia del motor", "1,200 ms")), null, null);
        assertEquals(List.of(new Presentation.Row("Detecciones", "0"),
                new Presentation.Row("Latencia", "1,200 ms")), report.indicators());
        assertTrue(Presentation.Result.failure(Mode.HISTORY, "Sin evidencia").indicators().isEmpty());
    }

    @Test
    void historicalNumbersAndAbstentionsAreLocalizedWithoutInventingMetrics() {
        assertEquals("0,883", Presentation.decimal("0.882957", 3));
        assertEquals("1,200", Presentation.format(1.2, 3));
        assertEquals("—", Presentation.decimal("", 4));
        var report = new Presentation.Result(Mode.HISTORY, Component.EMOSCAN, "Control", "",
                List.of(new Presentation.Row("Predicción", "Abstención"),
                        new Presentation.Row("Puntuación", "—"),
                        new Presentation.Row("Resultado", "Abstención esperada")), null, null);
        assertEquals(List.of(new Presentation.Row("Expresión visible", "Abstención"),
                new Presentation.Row("Resultado", "Abstención esperada")), report.indicators());
    }
}
