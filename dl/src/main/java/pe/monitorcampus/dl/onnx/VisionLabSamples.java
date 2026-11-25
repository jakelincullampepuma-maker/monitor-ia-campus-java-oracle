package pe.monitorcampus.dl.onnx;

import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.SyntheticImage;

/** Entradas fijas y procedurales para la demostración local. */
public final class VisionLabSamples {
    private VisionLabSamples() {}

    public static SyntheticImage face() {
        return SyntheticFaces.raster(SyntheticFaces.firstScene().image());
    }

    public static RgbImage objects() {
        return SyntheticObjects.firstTestScene().rgb();
    }
}
