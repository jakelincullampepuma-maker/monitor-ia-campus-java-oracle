package pe.monitorcampus.dl.onnx;

import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.RgbImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static pe.monitorcampus.dl.ObjectCategory.BOTTLE;
import static pe.monitorcampus.dl.ObjectCategory.CUP;

class YoloXPipelineTest {
    @Test
    void validatesDimensionsAndCopiesRgbBytesInBothDirections() {
        byte[] bytes = {7, 8, 9};
        var image = new RgbImage(1, 1, bytes);
        bytes[0] = 99;
        image.pixels()[0] = 88;
        assertEquals(7, image.pixels()[0]);
        assertThrows(NullPointerException.class, () -> new RgbImage(1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new RgbImage(0, 1, new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new RgbImage(2, 2, new byte[3]));
        assertThrows(IllegalArgumentException.class, () -> new RgbImage(1, 1, new byte[4]));
        assertThrows(IllegalArgumentException.class, () ->
                new RgbImage(Integer.MAX_VALUE, Integer.MAX_VALUE, new byte[0]));
    }

    @Test
    void preservesUnsignedRgbChannelOrderAndPadsWith114() {
        var prep = YoloXPipeline.prepare(new RgbImage(2, 1, new byte[] {(byte) 230, 15, 49, 14, 95, (byte) 208}));
        int plane = 640 * 640;
        assertEquals(640, prep.width());
        assertEquals(320, prep.height());
        assertEquals(320.0, prep.ratio());
        assertEquals(230f, prep.tensor()[0]);
        assertEquals(15f, prep.tensor()[plane]);
        assertEquals(49f, prep.tensor()[plane * 2]);
        assertEquals(208f, prep.tensor()[plane * 2 + 639]);
        assertEquals(114f, prep.tensor()[plane * 2 + 640 * 320]);
    }

    @Test
    void decodesGridAndProjectsBackToTheOriginalCanvas() {
        float[] raw = rawTensor();
        int index = 10 * 80 + 10;
        write(raw, index, 0, 0, 0, 0, 0.8f, BOTTLE.classIndex(), 0.75f);
        var hits = YoloXPipeline.decode(image(), raw, 0.5);
        assertEquals(1, hits.size());
        assertEquals(BOTTLE, hits.getFirst().category());
        assertEquals(new BoundingBox(38, 38, 4, 4), hits.getFirst().box());
        assertEquals(0.6, hits.getFirst().confidence().value(), 1e-6);
        assertThrows(IllegalArgumentException.class, () -> YoloXPipeline.decode(image(), new float[1], 0.5));
    }

    @Test
    void filtersTheWinningClassAndScoresWithoutRelabeling() {
        float[] raw = rawTensor();
        int start = 10 * 80 + 10;
        write(raw, start, 0, 0, 0, 0, 0.9f, BOTTLE.classIndex(), 0.7f);
        raw[start * YoloXPipeline.COLUMNS + 5 + 79] = 0.99f;
        write(raw, start + 1, 0, 0, 0, 0, 0.9f, CUP.classIndex(), 0.3f);
        write(raw, start + 2, 0, 0, 0, 0, Float.NaN, CUP.classIndex(), 0.98f);
        assertTrue(YoloXPipeline.decode(image(), raw, 0.5).isEmpty());
    }

    @Test
    void dropsNonFiniteBoxesAndPaddingAndClipsValidEdges() {
        float[] raw = rawTensor();
        write(raw, 0, 0, 0, 0, 0, 1f, BOTTLE.classIndex(), 0.9f);
        write(raw, 1, 0, 0, Float.POSITIVE_INFINITY, 0, 1f, BOTTLE.classIndex(), 0.9f);
        write(raw, 60 * 80 + 10, 0, 0, 0, 0, 1f, BOTTLE.classIndex(), 0.9f);
        var hits = YoloXPipeline.decode(image(), raw, 0.5);
        assertEquals(1, hits.size());
        assertEquals(new BoundingBox(0, 0, 2, 2), hits.getFirst().box());
    }

    @Test
    void performsPerClassNmsAndKeepsTheHigherScore() {
        float[] raw = rawTensor();
        int start = 10 * 80 + 10;
        write(raw, start, 0, 0, 0, 0, 1f, BOTTLE.classIndex(), 0.95f);
        write(raw, start + 1, -1, 0, 0, 0, 1f, BOTTLE.classIndex(), 0.80f);
        write(raw, start + 2, -2, 0, 0, 0, 1f, CUP.classIndex(), 0.90f);
        var results = YoloXPipeline.decode(image(), raw, 0.5);
        assertEquals(2, results.size());
        assertEquals(BOTTLE, results.getFirst().category());
        assertEquals(0.95, results.getFirst().confidence().value(), 1e-6);
        assertEquals(CUP, results.getLast().category());
        assertThrows(UnsupportedOperationException.class, results::clear);
        assertTrue(YoloXPipeline.decode(image(), rawTensor(), 0.5).isEmpty());
    }

    private static YoloXPipeline.Prepared image() {
        return new YoloXPipeline.Prepared(new float[0], 640, 320, 320, 160, 2.0);
    }

    private static float[] rawTensor() {
        return new float[YoloXPipeline.ROWS * YoloXPipeline.COLUMNS];
    }

    private static void write(float[] target, int row, float x, float y, float w, float h, float objectness,
                              int category, float confidence) {
        int base = row * YoloXPipeline.COLUMNS;
        target[base] = x;
        target[base + 1] = y;
        target[base + 2] = w;
        target[base + 3] = h;
        target[base + 4] = objectness;
        target[base + 5 + category] = confidence;
    }
}
