package pe.monitorcampus.dl.lab;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Lee únicamente las evidencias sintéticas registradas en el inventario de D3–D7. */
public final class EvidenceStore {
    private static final Map<String, String> INVENTORY = inventory();
    private final Path directory;

    public EvidenceStore(Path directory) {
        this.directory = directory;
    }

    private static Map<String, String> inventory() {
        try (var input = EvidenceStore.class.getResourceAsStream("evidence.sha256")) {
            if (input == null) {
                throw new IllegalStateException("Falta el inventario de evidencias");
            }
            var hashes = new HashMap<String, String>();
            for (String line : new String(input.readNBytes(65537), StandardCharsets.UTF_8).lines().toList()) {
                String[] fields = line.split(" ", 2);
                if (fields.length != 2 || !fields[0].matches("[a-f0-9]{64}") || hashes.put(fields[1], fields[0]) != null) {
                    throw new IllegalStateException("Inventario de evidencias inválido");
                }
            }
            return Map.copyOf(hashes);
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    public byte[] wav(String id) throws IOException {
        if (id == null || !id.matches("[0-9]{2}-[a-z]+")) {
            throw new IOException("Muestra WAV fuera del catálogo");
        }
        return verified("fase06-voz/wav/" + id + ".wav", 1_100_000);
    }

    public String csv(String relative) throws IOException {
        if (!relative.endsWith(".csv")) {
            throw new IOException("Se esperaba una tabla CSV del catálogo");
        }
        return new String(verified(relative, 262_144), StandardCharsets.UTF_8);
    }

    public BufferedImage png(String relative) throws IOException {
        if (!relative.endsWith(".png")) {
            throw new IOException("Se esperaba una imagen PNG del catálogo");
        }
        byte[] data = verified(relative, 2_097_152);
        try (var image = new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReadersByFormatName("png");
            if (!readers.hasNext()) {
                throw new IOException("Decodificador PNG no disponible");
            }
            var reader = readers.next();
            try {
                reader.setInput(image, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 2048 || height > 2048 || (long) width * height > 2_097_152) {
                    throw new IOException("Dimensiones de evidencia superiores al límite");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private byte[] verified(String relative, int maximum) throws IOException {
        String expected = INVENTORY.get(relative);
        if (expected == null || directory == null) {
            throw new IOException("Evidencia fuera del inventario o directorio no configurado");
        }
        Path root = directory.toRealPath();
        Path actual = root.resolve(relative).toRealPath();
        if (!actual.startsWith(root) || !Files.isRegularFile(actual)) {
            throw new IOException("Evidencia fuera del directorio autorizado");
        }
        try (var input = Files.newInputStream(actual)) {
            byte[] data = input.readNBytes(maximum + 1);
            if (data.length > maximum || !digest(data).equals(expected)) {
                throw new IOException("Evidencia con tamaño o SHA-256 no válido");
            }
            return data;
        }
    }

    private static String digest(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 no disponible", impossible);
        }
    }
}
