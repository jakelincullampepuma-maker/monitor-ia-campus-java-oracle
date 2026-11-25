package pe.monitorcampus.dl;

import java.util.Objects;

/** Píxeles RGB de 8 bits intercalados por filas, de una escena de ensayo sin personas. */
public final class RgbImage {
    private final int width;
    private final int height;
    private final byte[] pixels;

    public RgbImage(int width, int height, byte[] pixels) {
        Objects.requireNonNull(pixels, "pixels");
        RasterLimits.validate(width, height, 3, pixels.length);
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
