package pe.monitorcampus.dl.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pe.monitorcampus.application.ModelAvailability;
import pe.monitorcampus.dl.FaceDetector;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.SyntheticImage;
import pe.monitorcampus.dl.voice.VoiceRecognizer;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

class SyntheticLaboratoryTest {
    @TempDir
    Path temp;

    @Test
    void startsPendingAndNeverActivates() {
        try (var lab = new SyntheticLaboratory()) {
            assertEquals(List.of(Component.values()), lab.statuses().stream().map(Status::component).toList());
            for (var status : lab.statuses()) {
                assertEquals(State.NOT_LOADED, status.state());
                assertEquals(ModelAvailability.State.PENDING, status.availability().state());
                assertFalse(status.availability().activated());
            }
            assertEquals(new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0), lab.detectFaces());
            assertEquals(new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0), lab.recognizeCommand());
        }
    }

    @Test
    void simulatedEngineReceivesFixedFixtureAndOpensOnlyOnce() {
        try (var lab = new SyntheticLaboratory()) {
            var opens = new AtomicInteger();
            Experiment.Opener<SyntheticImage, FaceDetector.Detections> simulated = () -> {
                opens.incrementAndGet();
                return Experiment.Session.stateless(image -> {
                    assertEquals(320, image.width());
                    assertEquals(380, image.height());
                    return new InferenceResult.Success<>(new FaceDetector.Detections(List.of()), 12);
                });
            };
            assertEquals(State.READY, lab.faces().open(simulated).state());
            assertEquals(ModelAvailability.State.EXPERIMENTAL, lab.faces().open(simulated).availability().state());
            assertEquals(1, opens.get());
            assertInstanceOf(InferenceResult.Success.class, lab.detectFaces());
            assertEquals(State.NOT_LOADED, lab.status(Component.YOLOX_S).state());
        }
    }

    @Test
    void invalidConfigurationAndMissingFilesHaveControlledStatus() throws IOException {
        try (var lab = new SyntheticLaboratory()) {
            assertEquals(Issue.INVALID_CONFIGURATION, lab.openYuNet(null).issue());
            assertEquals(Issue.MISSING_RESOURCE, lab.openYuNet(temp.resolve("absent.onnx")).issue());
            assertEquals(Issue.INVALID_RESOURCE, lab.openYuNet(temp).issue());
            assertEquals(Issue.INVALID_CONFIGURATION, lab.openYoloX(temp.resolve("absent.onnx"), Double.NaN).issue());
            assertEquals(State.READY, lab.prepareEmoScan().state());
            assertInstanceOf(InferenceResult.Success.class, lab.classifyExpression());
        }
    }

    @Test
    void limitsRasterDimensionsAndMultiplicationBeforeCopy() {
        assertThrows(IllegalArgumentException.class, () -> new SyntheticImage(2049, 1, new byte[2049]));
        assertThrows(IllegalArgumentException.class, () -> new RgbImage(Integer.MAX_VALUE, Integer.MAX_VALUE, new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new SyntheticImage(2048, 1025, new byte[2048 * 1025]));
        assertThrows(IllegalArgumentException.class, () -> new RgbImage(2, 2, new byte[11]));
        assertEquals(2048, new SyntheticImage(2048, 1024, new byte[2048 * 1024]).width());
    }

    @Test
    void failureIsRedactedAndVoiceReturnsAnIntentWithoutAcademicDependencies() {
        try (var lab = new SyntheticLaboratory()) {
            lab.faces().open(() -> Experiment.Session.stateless(image -> {
                throw new IllegalStateException("sensitive local detail");
            }));
            lab.voice().open(() -> Experiment.Session.stateless(ignored -> new InferenceResult.Success<>(
                    new VoiceRecognizer.Recognition("consultar mis notas", "consultar mis notas",
                            VoiceRecognizer.Intent.SHOW_GRADES, 1), 5)));
            var failure = assertInstanceOf(InferenceResult.Failure.class, lab.detectFaces());
            assertEquals(InferenceResult.FailureReason.INFERENCE_ERROR, failure.reason());
            assertFalse(failure.toString().contains("sensitive"));
            var voice = assertInstanceOf(InferenceResult.Success.class, lab.recognizeCommand());
            assertEquals(VoiceRecognizer.Intent.SHOW_GRADES,
                    assertInstanceOf(VoiceRecognizer.Recognition.class, voice.value()).intent());
            var loader = SyntheticLaboratory.class.getClassLoader();
            assertThrows(ClassNotFoundException.class,
                    () -> Class.forName("pe.monitorcampus.backend.BackendApplication", false, loader));
            assertThrows(ClassNotFoundException.class,
                    () -> Class.forName("pe.monitorcampus.oracleadapter.OracleConfiguration", false, loader));
        }
    }

    @Test
    void closeFailureDoesNotPreventClosingOtherComponents() {
        var lab = new SyntheticLaboratory();
        var closed = new AtomicInteger();
        lab.faces().open(() -> new Experiment.Session<>(image -> null, () -> {
            closed.incrementAndGet();
            throw new IOException("sensitive location");
        }));
        lab.voice().open(() -> new Experiment.Session<>(ignored -> null, closed::incrementAndGet));

        lab.close();
        lab.close();
        assertEquals(2, closed.get());
        assertEquals(Issue.CLOSE_ERROR, lab.status(Component.YUNET).issue());
        assertEquals(State.CLOSED, lab.prepareEmoScan().state());
        assertTrue(lab.statuses().stream().allMatch(status -> status.state() == State.CLOSED));
    }

    @Test
    void independentSlotsCanProgressWhileOneIsRunningAndCloseWaitsForIt() throws Exception {
        var lab = new SyntheticLaboratory();
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var closes = new AtomicInteger();
        lab.faces().open(() -> new Experiment.Session<>(image -> {
            started.countDown();
            try {
                assertTrue(release.await(5, TimeUnit.SECONDS));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(interrupted);
            }
            return new InferenceResult.Success<>(new FaceDetector.Detections(List.of()), 0);
        }, closes::incrementAndGet));
        try (lab; var executor = Executors.newFixedThreadPool(2)) {
            var inference = executor.submit(() -> { return lab.detectFaces(); });
            try {
                assertTrue(started.await(5, TimeUnit.SECONDS));
                var unloading = executor.submit(() -> lab.unload(Component.YUNET));
                assertEquals(State.NOT_LOADED, lab.status(Component.FIGURES).state());
                assertEquals(0, closes.get());
                release.countDown();
                assertInstanceOf(InferenceResult.Success.class, inference.get(5, TimeUnit.SECONDS));
                assertEquals(State.CLOSED, unloading.get(5, TimeUnit.SECONDS).state());
                assertEquals(1, closes.get());
            } finally {
                release.countDown();
            }
        }
    }

    @Test
    void upstreamPomsKeepTheDependencyDirection() throws Exception {
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        for (String module : List.of("application", "domain", "contracts", "backend")) {
            var pom = Path.of("..", module, "pom.xml");
            var nodes = factory.newDocumentBuilder().parse(pom.toFile()).getElementsByTagName("artifactId");
            for (int index = 0; index < nodes.getLength(); index++) {
                assertNotEquals("campus-dl", nodes.item(index).getTextContent().strip(), module);
            }
        }
    }
}
