package pe.monitorcampus.dl.lab;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.SyntheticImage;
import pe.monitorcampus.dl.emoscan.EmoScanClassifier;
import pe.monitorcampus.dl.neural.ShapeNetwork;
import pe.monitorcampus.dl.onnx.VisionLabSamples;

/** Cada familia se genera una vez, al primer uso. Los rasteres son inmutables. */
final class FixtureInputs {
    private FixtureInputs() {}

    static SyntheticImage face(String id) {
        return lookup(Faces.VALUES, id);
    }

    static RgbImage object(String id) {
        return lookup(Objects.VALUES, id);
    }

    static SyntheticImage expression(String id) {
        return lookup(Expressions.VALUES, id);
    }

    static float[] figure(String id) {
        return ShapeNetwork.features(lookup(Figures.VALUES, id).image());
    }

    private static <T> T lookup(Map<String, T> values, String id) {
        var value = values.get(id);
        if (value == null) {
            throw new IllegalArgumentException("La muestra no pertenece al catálogo");
        }
        return value;
    }

    private static final class Faces {
        private static final Map<String, SyntheticImage> VALUES = VisionLabSamples.faces().stream()
                .collect(Collectors.toUnmodifiableMap(VisionLabSamples.FaceSample::id, VisionLabSamples.FaceSample::input));
    }

    private static final class Objects {
        private static final Map<String, RgbImage> VALUES = VisionLabSamples.objectScenes().stream()
                .collect(Collectors.toUnmodifiableMap(VisionLabSamples.ObjectSample::id, VisionLabSamples.ObjectSample::input));
    }

    private static final class Expressions {
        private static final Map<String, SyntheticImage> VALUES = EmoScanClassifier.laboratoryDrawings().stream()
                .collect(Collectors.toUnmodifiableMap(EmoScanClassifier.LabDrawing::id, EmoScanClassifier.LabDrawing::image));
    }

    private static final class Figures {
        // Un control ambiguo puede carecer de rasgos válidos. Se aísla por muestra antes de la inferencia.
        private static final Map<String, ShapeNetwork.LabFigure> VALUES = ShapeNetwork.laboratoryFigures().stream()
                .collect(Collectors.toUnmodifiableMap(ShapeNetwork.LabFigure::id, Function.identity()));
    }
}
