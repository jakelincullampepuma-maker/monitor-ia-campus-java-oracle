package pe.monitorcampus.dl.onnx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.FaceDetector.Detection;
import pe.monitorcampus.dl.Score;
import pe.monitorcampus.dl.SyntheticImage;

final class YuNetPipeline {
    static final int INPUT_SIZE = 640;
    static final double SCORE_THRESHOLD = 0.9f;
    static final double NMS_THRESHOLD = 0.3f;
    private static final int TOP_K = 5000;

    private YuNetPipeline() {}

    static Prepared prepare(SyntheticImage image) {
        double scale = INPUT_SIZE / (double) Math.max(image.width(), image.height());
        int width = Math.max(1, (int) Math.round(image.width() * scale));
        int height = Math.max(1, (int) Math.round(image.height() * scale));
        double sourceStepX = image.width() / (double) width;
        double sourceStepY = image.height() / (double) height;
        byte[] source = image.pixels();
        int planeSize = INPUT_SIZE * INPUT_SIZE;
        float[] tensor = new float[3 * planeSize];

        // YuNet recibe BGR sin media ni escalado de intensidad. El relleno derecho e inferior es cero.
        for (int y = 0; y < height; y++) {
            double sourceY = Math.clamp((y + 0.5) * sourceStepY - 0.5, 0.0, image.height() - 1.0);
            int y0 = (int) sourceY;
            int y1 = Math.min(y0 + 1, image.height() - 1);
            for (int x = 0; x < width; x++) {
                double sourceX = Math.clamp((x + 0.5) * sourceStepX - 0.5, 0.0, image.width() - 1.0);
                int x0 = (int) sourceX;
                int x1 = Math.min(x0 + 1, image.width() - 1);
                double upper = interpolate(source[y0 * image.width() + x0], source[y0 * image.width() + x1], sourceX - x0);
                double lower = interpolate(source[y1 * image.width() + x0], source[y1 * image.width() + x1], sourceX - x0);
                tensor[y * INPUT_SIZE + x] = Math.round(upper + (lower - upper) * (sourceY - y0));
            }
        }
        System.arraycopy(tensor, 0, tensor, planeSize, planeSize);
        System.arraycopy(tensor, 0, tensor, 2 * planeSize, planeSize);
        return new Prepared(tensor, width, height, image.width(), image.height());
    }

    private static double interpolate(byte left, byte right, double fraction) {
        int a = Byte.toUnsignedInt(left);
        return a + (Byte.toUnsignedInt(right) - a) * fraction;
    }

    static void decodeScale(List<Candidate> candidates, int stride, float[] cls, float[] obj, float[] boxes) {
        int grid = INPUT_SIZE / stride;
        for (int cell = 0; cell < grid * grid; cell++) {
            if (!Float.isFinite(cls[cell]) || !Float.isFinite(obj[cell])) {
                continue;
            }
            double confidence = Math.sqrt(Math.clamp(cls[cell], 0f, 1f) * Math.clamp(obj[cell], 0f, 1f));
            if (confidence < SCORE_THRESHOLD) {
                continue;
            }
            int offset = cell * 4;
            double centerX = (cell % grid + (double) boxes[offset]) * stride;
            double centerY = (cell / grid + (double) boxes[offset + 1]) * stride;
            double width = Math.exp(boxes[offset + 2]) * stride;
            double height = Math.exp(boxes[offset + 3]) * stride;
            double left = centerX - width / 2;
            double top = centerY - height / 2;
            double right = centerX + width / 2;
            double bottom = centerY + height / 2;
            if (Double.isFinite(left) && Double.isFinite(top) && Double.isFinite(right) && Double.isFinite(bottom)
                    && right > left && bottom > top && Double.isFinite((right - left) * (bottom - top))) {
                candidates.add(new Candidate(left, top, right, bottom, confidence));
            }
        }
    }

    static List<Detection> finish(Prepared image, List<Candidate> candidates) {
        List<Candidate> sorted = candidates.stream()
                .sorted(Comparator.comparingDouble(Candidate::confidence).reversed()).limit(TOP_K).toList();
        List<Candidate> retained = new ArrayList<>();
        List<Detection> detections = new ArrayList<>();
        for (Candidate candidate : sorted) {
            BoundingBox box = mapBox(image, candidate);
            if (box == null || retained.stream().anyMatch(other -> candidate.iou(other) > NMS_THRESHOLD)) {
                continue;
            }
            retained.add(candidate);
            detections.add(new Detection(box, new Score(candidate.confidence())));
        }
        return List.copyOf(detections);
    }

    static BoundingBox mapBox(Prepared image, Candidate candidate) {
        double left = Math.clamp(candidate.left(), 0.0, (double) image.width());
        double right = Math.clamp(candidate.right(), 0.0, (double) image.width());
        double top = Math.clamp(candidate.top(), 0.0, (double) image.height());
        double bottom = Math.clamp(candidate.bottom(), 0.0, (double) image.height());
        if (right <= left || bottom <= top) {
            return null;
        }
        double scaleX = image.originalWidth() / (double) image.width();
        double scaleY = image.originalHeight() / (double) image.height();
        int x = (int) Math.floor(left * scaleX);
        int y = (int) Math.floor(top * scaleY);
        int endX = Math.min(image.originalWidth(), (int) Math.ceil(right * scaleX));
        int endY = Math.min(image.originalHeight(), (int) Math.ceil(bottom * scaleY));
        if (endX <= x || endY <= y) {
            return null;
        }
        return new BoundingBox(x, y, endX - x, endY - y);
    }

    record Prepared(float[] tensor, int width, int height, int originalWidth, int originalHeight) {}

    record Candidate(double left, double top, double right, double bottom, double confidence) {
        double iou(Candidate other) {
            double overlap = Math.max(0, Math.min(right, other.right) - Math.max(left, other.left))
                    * Math.max(0, Math.min(bottom, other.bottom) - Math.max(top, other.top));
            double area = (right - left) * (bottom - top);
            double otherArea = (other.right - other.left) * (other.bottom - other.top);
            return overlap / (area + otherArea - overlap);
        }
    }
}
