package pe.monitorcampus.dl.emoscan;

import java.util.Arrays;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.EmotionCandidate.Expression;
import pe.monitorcampus.dl.emoscan.SyntheticExpressions.Split;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SyntheticExpressionsTest {
    @Test
    void fixedSeedReproducesGeometryLabelsAndPixels() {
        var first = SyntheticExpressions.generate(Split.TEST);
        var second = SyntheticExpressions.generate(Split.TEST);
        assertEquals(93, first.size());
        for (int i = 0; i < first.size(); i++) {
            var a = first.get(i);
            var b = second.get(i);
            assertEquals(a.id(), b.id());
            assertEquals(a.kind(), b.kind());
            assertEquals(a.label(), b.label());
            assertEquals(a.image().width(), b.image().width());
            assertEquals(a.image().height(), b.image().height());
            assertArrayEquals(a.image().pixels(), b.image().pixels());
        }
    }

    @Test
    void partitionsKeepFamiliesAndExactRasterCopiesApartAndBalanceLabels() {
        var priorFamilies = new HashSet<Integer>();
        var priorImageHashes = new HashSet<Integer>();
        for (Split split : Split.values()) {
            var set = SyntheticExpressions.generate(split);
            for (Expression label : Expression.values()) {
                assertEquals((long) split.families * 3, set.stream()
                        .filter(item -> item.label().orElse(null) == label).count());
            }
            var currentFamilies = new HashSet<Integer>();
            var currentImageHashes = new HashSet<Integer>();
            for (var sample : set) {
                assertFalse(priorFamilies.contains(sample.family()));
                int fingerprint = Arrays.hashCode(sample.image().pixels());
                assertFalse(priorImageHashes.contains(fingerprint));
                currentFamilies.add(sample.family());
                currentImageHashes.add(fingerprint);
            }
            priorFamilies.addAll(currentFamilies);
            priorImageHashes.addAll(currentImageHashes);
        }
    }
}
