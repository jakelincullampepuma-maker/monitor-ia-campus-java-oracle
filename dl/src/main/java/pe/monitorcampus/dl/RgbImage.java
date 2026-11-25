package pe.monitorcampus.dl;

import java.util.Objects;

/** Píxeles RGB de 8 bits intercalados por filas, de una escena de ensayo sin personas. */
public final class RgbImage {
    private final int width;
    private final int height;
    private final byte[] pixels;

    public RgbImage(int width, int height, byte[] pixels) {
        Objects.requireNonNull(pixels, "pixels");
        if (width <= 0 || height <= 0 || pixels.length % 3 != 0
                || (long) width * height != pixels.length / 3) {
            throw new IllegalArgumentException("Expected positive dimensions and exactly three bytes per pixel");
        }
        this.width = width;
        this.height = height;
        this.pixels = pixels.clone();
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public byte[] pixels() {
        return pixels.clone();
    }
}
