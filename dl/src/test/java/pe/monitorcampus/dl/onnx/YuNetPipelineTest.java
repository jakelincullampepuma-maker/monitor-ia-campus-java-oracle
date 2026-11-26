package pe.monitorcampus.dl.onnx;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.SyntheticImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YuNetPipelineTest {
    @Test
    void resizeReplicatesUnsignedGrayscaleIntoBgrAndPadsWithZero() {
        var input = new SyntheticImage(2, 1, new byte[] {(byte) 128, (byte) 255});
        var prepared = YuNetPipeline.prepare(input);
        int full = YuNetPipeline.INPUT_SIZE;
        int plane = full * full;
        assertEquals(640, prepared.width());
        assertEquals(320, prepared.height());
        assertEquals(3 * plane, prepared.tensor().length);
        assertEquals(128, prepared.tensor()[0]);
        assertEquals(255, prepared.tensor()[639]);
        assertEquals(191, prepared.tensor()[319]);
        for (int channel = 0; channel < 3; channel++) {
            assertEquals(191, prepared.tensor()[channel * plane + 319]);
            assertEquals(0, prepared.tensor()[channel * plane + 320 * full]);
        }
    }

    @Test
    void portraitUsesRightPadding() {
        var prepared = YuNetPipeline.prepare(new SyntheticImage(1, 2, new byte[] {17, 99}));
        assertEquals(320, prepared.width());
        assertEquals(640, prepared.height());
        assertEquals(17, prepared.tensor()[319]);
        assertEquals(0, prepared.tensor()[320]);
        assertEquals(99, prepared.tensor()[639 * 640]);
    }

    @Test
    void convertsBytesFromGrayscaleRasterAndRejectsRgbInput() {
        var gray = new BufferedImage(1, 1, BufferedImage.TYPE_BYTE_GRAY);
        gray.getRaster().setSample(0, 0, 0, 220);
        assertEquals(220, Byte.toUnsignedInt(SyntheticFaces.raster(gray).pixels()[0]));
        assertThrows(IllegalArgumentException.class,
                () -> SyntheticFaces.raster(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB)));
    }

    @Test
    void decodesGridAndClampsRejectsLowAndNonFiniteScoresAndRejectsMalformedBoxes() {
        int cells = 20 * 20;
        float[] cls = new float[cells];
        float[] obj = new float[cells];
        float[] boxes = new float[cells * 4];
        cls[21] = 1.3f;
        obj[21] = 1f;
        boxes[21 * 4] = 0.5f;
        boxes[21 * 4 + 1] = 0.5f;
        cls[22] = 0.5f;
        obj[22] = 1f;
        cls[23] = Float.NaN;
        obj[23] = 1f;
        cls[24] = -0.5f;
        obj[24] = 1f;
        cls[25] = 1f;
        obj[25] = 1f;
        boxes[25 * 4 + 2] = Float.POSITIVE_INFINITY;
        var candidates = new ArrayList<YuNetPipeline.Candidate>();
        YuNetPipeline.decodeScale(candidates, 32, cls, obj, boxes);
        assertEquals(List.of(new YuNetPipeline.Candidate(32, 32, 64, 64, 1)), candidates);
    }

    @Test
    void mapsCoordinatesBackClipsAtEdgesAndRejectsPadding() {
        var prepared = new YuNetPipeline.Prepared(new float[0], 640, 320, 200, 100);
        var clipped = new YuNetPipeline.Candidate(-10, 32, 320, 345, 0.95);
        var padding = new YuNetPipeline.Candidate(30, 322, 80, 390, 0.99);
        assertEquals(new BoundingBox(0, 10, 100, 90), YuNetPipeline.mapBox(prepared, clipped));
        assertNull(YuNetPipeline.mapBox(prepared, padding));
        assertNull(YuNetPipeline.mapBox(prepared, new YuNetPipeline.Candidate(30, 80, 29, 85, 0.99)));
    }

    @Test
    void nmsKeepsHigherScoreLeavesSeparatedDetectionsAndReturnsAnEmptyResult() {
        var prepared = new YuNetPipeline.Prepared(new float[0], 640, 640, 640, 640);
        var first = new YuNetPipeline.Candidate(10, 12, 70, 76, 0.98);
        var duplicate = new YuNetPipeline.Candidate(12, 14, 72, 78, 0.91);
        var second = new YuNetPipeline.Candidate(175, 150, 240, 220, 0.95);
        var retained = YuNetPipeline.finish(prepared, List.of(duplicate, second, first));
        assertTrue(first.iou(duplicate) > YuNetPipeline.NMS_THRESHOLD);
        assertFalse(first.iou(second) > YuNetPipeline.NMS_THRESHOLD);
        assertEquals(List.of(new BoundingBox(10, 12, 60, 64), new BoundingBox(175, 150, 65, 70)),
                retained.stream().map(hit -> hit.box()).toList());
        assertEquals(0.98, retained.getFirst().confidence().value());
        assertTrue(YuNetPipeline.finish(prepared, List.of()).isEmpty());
    }
}
