package pe.monitorcampus.dl.neural;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapeNetworkTest {
    @Test
    void regeneratesIdenticalRastersWithDisjointFamilies() {
        var previous = new HashSet<Integer>();
        for (var split : ShapeCorpus.Split.values()) {
            var first = ShapeCorpus.create(split);
            var second = ShapeCorpus.create(split);
            for (int i = 0; i < first.size(); i++) {
                var a = first.get(i);
                var b = second.get(i);
                assertEquals(a.id(), b.id());
                assertEquals(a.label(), b.label());
                assertArrayEquals(ShapeNetwork.features(a.image()), ShapeNetwork.features(b.image()));
            }
            var families = first.stream().map(ShapeCorpus.Sample::family).collect(Collectors.toSet());
            assertTrue(java.util.Collections.disjoint(previous, families));
            previous.addAll(families);
        }
    }

    @Test
    void trainsDeterministicallyAndExportsIdenticalOnnx() {
        var first = ShapeNetwork.train();
        var second = ShapeNetwork.train();
        assertEquals(first.selectedEpoch(), second.selectedEpoch());
        assertEquals(first.history(), second.history());
        assertArrayEquals(first.network().toOnnx(), second.network().toOnnx());
        var best = first.history().get(first.selectedEpoch() - 1);
        assertTrue(first.history().stream().allMatch(epoch -> best.validationLoss() <= epoch.validationLoss()));
    }

    @Test
    void validatesImagesAndNonFiniteOrOutOfRangeFeatures() {
        var blank = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        var g = blank.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 32, 32);
        } finally {
            g.dispose();
        }
        assertThrows(IllegalArgumentException.class, () -> ShapeNetwork.features(blank));
        assertThrows(IllegalArgumentException.class, () -> ShapeNetwork.features(new BufferedImage(1, 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> ShapeNetwork.validate(new float[1]));
        for (float bad : new float[] {Float.NaN, Float.POSITIVE_INFINITY, -1, 2}) {
            float[] input = new float[ShapeNetwork.INPUT];
            input[0] = bad;
            assertThrows(IllegalArgumentException.class, () -> ShapeNetwork.validate(input));
        }
    }

    @Test
    void emitsValidScoresAndAReproducibleBaseline() {
        var image = ShapeCorpus.create(ShapeCorpus.Split.VALIDATION).getFirst();
        var features = ShapeNetwork.features(image.image());
        var prediction = ShapeNetwork.train().network().predict(features);
        assertEquals(3, prediction.length);
        assertEquals(1.0, prediction[0] + prediction[1] + prediction[2], 1e-6);
        for (float score : prediction) {
            assertTrue(score >= 0 && score <= 1);
        }
        int first = ShapeNetwork.baseline(features, ShapeNetwork.prototypes());
        assertTrue(first >= 0 && first < 3);
        assertEquals(first, ShapeNetwork.baseline(features, ShapeNetwork.prototypes()));
    }

    @Test
    void computesLossPrecisionRecallAndF1() {
        assertEquals(Math.log(2), ShapeNetwork.loss(0.5), 1e-9);
        var counts = new FigureMetrics();
        counts.add(0, 0);
        counts.add(0, 1);
        counts.add(1, 0);
        counts.add(1, 1);
        assertEquals(0.5, counts.accuracy());
        assertEquals(new FigureMetrics.ClassStats(0.5, 0.5, 0.5), counts.stats(0));
        assertTrue(Double.isNaN(counts.stats(2).recall()));
    }
}
