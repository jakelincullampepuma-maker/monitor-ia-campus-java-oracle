package pe.monitorcampus.dl.onnx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;

/** Lectura acotada de artefactos ONNX fijados por el experimento. */
public final class LocalOnnxFile {
    private LocalOnnxFile() {}

    public static byte[] readVerified(Path path, String model, int size, String sha256) throws IOException {
        Objects.requireNonNull(path, "path");
        if (size <= 0 || size > 64 * 1024 * 1024) {
            throw new IllegalArgumentException("Invalid expected ONNX size");
        }
        if (!Files.isRegularFile(path) || !path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".onnx")) {
            throw new IOException("Expected a local regular .onnx file");
        }
        try (var stream = Files.newInputStream(path)) {
            byte[] bytes = stream.readNBytes(size + 1);
            if (bytes.length != size || !sha256.equals(digest(bytes))) {
                throw new IOException("Invalid size or SHA-256 for the " + model + " model");
            }
            return bytes;
        }
    }

    private static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by Java", impossible);
        }
    }
}
