package pe.monitorcampus.dl;

import java.util.Objects;

/**
 * Caja en píxeles con origen superior izquierdo. Los bordes derecho e inferior son exclusivos.
 */
public record BoundingBox(int x, int y, int width, int height) {
    public BoundingBox {
        if (x < 0 || y < 0 || width <= 0 || height <= 0
                || (long) x + width > Integer.MAX_VALUE || (long) y + height > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Box must have a non-negative origin and valid positive extents");
        }
    }

    public boolean fitsWithin(SyntheticImage image) {
        Objects.requireNonNull(image, "image");
        return x + width <= image.width() && y + height <= image.height();
    }
}
