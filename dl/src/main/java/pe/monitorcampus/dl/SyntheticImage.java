package pe.monitorcampus.dl;

import java.util.Objects;

/**
 * Raster sintético de 8 bits en escala de grises, por filas desde la esquina superior izquierda.
 * Quien llama debe garantizar que la imagen sea sintética.
 */
public final class SyntheticImage {
    private final int width;
    private final int height;
    private final byte[] pixels;

    public SyntheticImage(int width, int height, byte[] pixels) {
        Objects.requireNonNull(pixels, "pixels");
        RasterLimits.validate(width, height, 1, pixels.length);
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

    /** Devuelve una copia. Cada byte representa un valor sin signo de 0 a 255. */
    public byte[] pixels() {
        return pixels.clone();
    }
}
