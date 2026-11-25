package pe.monitorcampus.dl.emoscan;

import java.util.Objects;
import java.util.Optional;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.SyntheticImage;

final class ExpressionGeometry {
    static final int GRID = 48;
    private static final int MIN_CANVAS = 32;
    private static final int FOREGROUND = 128;

    record Features(BoundingBox box, double mouth, double brow) {
        boolean conflicting() {
            return mouth >= 0.32 && brow >= 0.32;
        }
    }

    private ExpressionGeometry() {}

    static Optional<Features> extract(SyntheticImage image) {
        Objects.requireNonNull(image, "image");
        int width = image.width();
        int height = image.height();
        if (width < MIN_CANVAS || height < MIN_CANVAS) {
            throw new IllegalArgumentException("Expected a synthetic canvas of at least 32 by 32 pixels");
        }
        byte[] pixels = image.pixels();
        var crop = findCrop(pixels, width, height);
        if (crop.isEmpty()) {
            return Optional.empty();
        }
        var box = crop.orElseThrow();
        float[] grid = normalize(pixels, width, box);
        double leftEye = inkY(grid, 11, 22, 20, 26);
        double rightEye = inkY(grid, 28, 22, 37, 26);
        double middle = inkY(grid, 21, 30, 27, 42);
        double mouthEnds = average(inkY(grid, 13, 30, 18, 42), inkY(grid, 30, 30, 35, 42));
        double inner = average(inkY(grid, 18, 10, 22, 21), inkY(grid, 26, 10, 30, 21));
        double outer = average(inkY(grid, 10, 10, 14, 20), inkY(grid, 34, 10, 38, 20));
        double mouth = (middle - mouthEnds) / 4.0;
        double brow = (inner - outer) / 4.0;
        if (!Double.isFinite(leftEye + rightEye + mouth + brow)) {
            return Optional.empty();
        }
        return Optional.of(new Features(box, mouth, brow));
    }

    private static Optional<BoundingBox> findCrop(byte[] pixels, int width, int height) {
        int left = width;
        int top = height;
        int right = -1;
        int bottom = -1;
        int count = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (Byte.toUnsignedInt(pixels[y * width + x]) >= FOREGROUND) {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x);
                    bottom = Math.max(bottom, y);
                    count++;
                }
            }
        }
        int boxWidth = right - left + 1;
        int boxHeight = bottom - top + 1;
        if (boxWidth < 26 || boxHeight < 26 || left == 0 || top == 0 || right == width - 1 || bottom == height - 1) {
            return Optional.empty();
        }
        double fill = count / ((double) boxWidth * boxHeight);
        double aspect = boxWidth / (double) boxHeight;
        if (fill < 0.55 || fill > 0.90 || aspect < 0.50 || aspect > 1.45) {
            return Optional.empty();
        }
        return Optional.of(new BoundingBox(left, top, boxWidth, boxHeight));
    }

    static float[] normalize(byte[] pixels, int width, BoundingBox box) {
        float[] grid = new float[GRID * GRID];
        for (int y = 0; y < GRID; y++) {
            int sourceY = box.y() + (int) ((y + 0.5) * box.height() / GRID);
            for (int x = 0; x < GRID; x++) {
                int sourceX = box.x() + (int) ((x + 0.5) * box.width() / GRID);
                grid[y * GRID + x] = Byte.toUnsignedInt(pixels[sourceY * width + sourceX]) / 255f;
            }
        }
        return grid;
    }

    private static double inkY(float[] grid, int left, int top, int right, int bottom) {
        double weightedY = 0;
        double mass = 0;
        for (int y = top; y < bottom; y++) {
            for (int x = left; x < right; x++) {
                double ink = Math.max(0, 0.50 - grid[y * GRID + x]);
                weightedY += y * ink;
                mass += ink;
            }
        }
        return mass >= 0.12 ? weightedY / mass : Double.NaN;
    }

    private static double average(double a, double b) {
        return (a + b) * 0.5;
    }
}
