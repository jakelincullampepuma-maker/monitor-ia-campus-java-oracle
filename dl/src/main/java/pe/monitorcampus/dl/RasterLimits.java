package pe.monitorcampus.dl;

final class RasterLimits {
    private static final int MAX_DIMENSION = 2048;
    private static final int MAX_PIXELS = 2_097_152;

    private RasterLimits() {}

    static void validate(int width, int height, int channels, int bytes) {
        long pixels = (long) width * height;
        if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION
                || pixels > MAX_PIXELS || pixels * channels != bytes) {
            throw new IllegalArgumentException("Invalid dimensions or byte count for an experimental raster");
        }
    }
}
