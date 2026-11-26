package pe.monitorcampus.dl.onnx;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.ObjectCategory;
import pe.monitorcampus.dl.ObjectDetector.Detection;
import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.Score;

final class YoloXPipeline {
    static final int INPUT_SIZE = 640;
    static final int ROWS = 8400;
    static final int COLUMNS = 85;
    private static final int[] STRIDES = {8, 16, 32};
    private static final double NMS_THRESHOLD = 0.5;
    private static final ObjectCategory[] ALLOWED = new ObjectCategory[COLUMNS - 5];

    static {
        for (ObjectCategory category : ObjectCategory.values()) {
            ALLOWED[category.classIndex()] = category;
        }
    }

    private YoloXPipeline() {}

    static Prepared prepare(RgbImage image) {
        double ratio = INPUT_SIZE / (double) Math.max(image.width(), image.height());
        int width = image.width() >= image.height() ? INPUT_SIZE : Math.max(1, (int) (image.width() * ratio));
        int height = image.height() >= image.width() ? INPUT_SIZE : Math.max(1, (int) (image.height() * ratio));
        double stepX = image.width() / (double) width;
        double stepY = image.height() / (double) height;
        byte[] source = image.pixels();
        int plane = INPUT_SIZE * INPUT_SIZE;
        float[] tensor = new float[3 * plane];
        Arrays.fill(tensor, 114f);

        for (int y = 0; y < height; y++) {
            double sourceY = Math.clamp((y + 0.5) * stepY - 0.5, 0.0, image.height() - 1.0);
            int y0 = (int) sourceY;
            int y1 = Math.min(y0 + 1, image.height() - 1);
            for (int x = 0; x < width; x++) {
                double sourceX = Math.clamp((x + 0.5) * stepX - 0.5, 0.0, image.width() - 1.0);
                int x0 = (int) sourceX;
                int x1 = Math.min(x0 + 1, image.width() - 1);
                int upper = (y0 * image.width() + x0) * 3;
                int lower = (y1 * image.width() + x0) * 3;
                int delta = (x1 - x0) * 3;
                for (int c = 0; c < 3; c++) {
                    double a = interpolate(source[upper + c], source[upper + delta + c], sourceX - x0);
                    double b = interpolate(source[lower + c], source[lower + delta + c], sourceX - x0);
                    tensor[c * plane + y * INPUT_SIZE + x] = Math.round(a + (b - a) * (sourceY - y0));
                }
            }
        }
        return new Prepared(tensor, width, height, image.width(), image.height(), ratio);
    }

    private static double interpolate(byte a, byte b, double fraction) {
        int left = Byte.toUnsignedInt(a);
        return left + (Byte.toUnsignedInt(b) - left) * fraction;
    }

    static List<Detection> decode(Prepared image, float[] tensor, double minimum) {
        if (tensor.length != ROWS * COLUMNS) {
            throw new IllegalArgumentException("Expected the YOLOX [1,8400,85] tensor");
        }
        List<Candidate> candidates = new ArrayList<>();
        int row = 0;
        for (int stride : STRIDES) {
            int cells = INPUT_SIZE / stride;
            for (int y = 0; y < cells; y++) {
                for (int x = 0; x < cells; x++, row++) {
                    decodeRow(tensor, row * COLUMNS, stride, x, y, minimum, candidates);
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::confidence).reversed());
        List<Candidate> kept = new ArrayList<>();
        List<Detection> detections = new ArrayList<>();
        for (Candidate candidate : candidates) {
            BoundingBox box = project(image, candidate);
            if (box == null || kept.stream().anyMatch(prior -> prior.category() == candidate.category()
                    && candidate.iou(prior) > NMS_THRESHOLD)) {
                continue;
            }
            kept.add(candidate);
            detections.add(new Detection(candidate.category(), box, new Score(candidate.confidence())));
        }
        return List.copyOf(detections);
    }

    private static void decodeRow(float[] values, int offset, int stride, int x, int y, double minimum,
                                  List<Candidate> candidates) {
        float objectness = values[offset + 4];
        if (!(objectness > minimum && objectness <= 1)) {
            return;
        }
        int winner = 0;
        float highest = -1;
        for (int c = 0; c < ALLOWED.length; c++) {
            float value = values[offset + 5 + c];
            if (value > highest && value <= 1) {
                highest = value;
                winner = c;
            }
        }
        ObjectCategory category = ALLOWED[winner];
        double confidence = objectness * highest;
        if (category == null || confidence <= minimum) {
            return;
        }
        double centerX = (x + (double) values[offset]) * stride;
        double centerY = (y + (double) values[offset + 1]) * stride;
        double halfW = Math.exp(values[offset + 2]) * stride / 2;
        double halfH = Math.exp(values[offset + 3]) * stride / 2;
        double left = centerX - halfW;
        double top = centerY - halfH;
        double right = centerX + halfW;
        double bottom = centerY + halfH;
        if (Double.isFinite(left) && Double.isFinite(top) && Double.isFinite(right) && Double.isFinite(bottom)
                && right > left && bottom > top && Double.isFinite((right - left) * (bottom - top))) {
            candidates.add(new Candidate(category, left, top, right, bottom, confidence));
        }
    }

    private static BoundingBox project(Prepared image, Candidate candidate) {
        double left = Math.clamp(candidate.left(), 0.0, (double) image.width());
        double top = Math.clamp(candidate.top(), 0.0, (double) image.height());
        double right = Math.clamp(candidate.right(), 0.0, (double) image.width());
        double bottom = Math.clamp(candidate.bottom(), 0.0, (double) image.height());
        if (right <= left || bottom <= top) {
            return null;
        }
        int x = (int) Math.floor(left / image.ratio());
        int y = (int) Math.floor(top / image.ratio());
        int endX = Math.min(image.originalWidth(), (int) Math.ceil(right / image.ratio()));
        int endY = Math.min(image.originalHeight(), (int) Math.ceil(bottom / image.ratio()));
        return endX > x && endY > y ? new BoundingBox(x, y, endX - x, endY - y) : null;
    }

    record Prepared(float[] tensor, int width, int height, int originalWidth, int originalHeight, double ratio) {}

    private record Candidate(ObjectCategory category, double left, double top, double right, double bottom,
                             double confidence) {
        double iou(Candidate other) {
            double overlap = Math.max(0, Math.min(right, other.right) - Math.max(left, other.left))
                    * Math.max(0, Math.min(bottom, other.bottom) - Math.max(top, other.top));
            double area = (right - left) * (bottom - top);
            double otherArea = (other.right - other.left) * (other.bottom - other.top);
            return overlap / (area + otherArea - overlap);
        }
    }
}
