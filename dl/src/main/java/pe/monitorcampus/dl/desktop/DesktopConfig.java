package pe.monitorcampus.dl.desktop;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Component;

public record DesktopConfig(Path yuNet, Path yolo, Path figures, Path voice, Path evidence, double threshold,
                            Map<Component, List<Catalog.Sample>> samples) {
    private static final Set<String> KEYS = Set.of("model.yunet", "model.yolox", "model.figures", "model.vosk",
            "evidence.dir", "yolox.threshold", "samples.YUNET", "samples.EMOSCAN", "samples.YOLOX_S",
            "samples.VOICE", "samples.FIGURES");

    public DesktopConfig {
        samples = Map.copyOf(samples);
    }

    public static DesktopConfig read(Path file) throws IOException {
        var values = new Properties();
        Path directory = Path.of(".").toAbsolutePath();
        if (file != null) {
            directory = file.toAbsolutePath().getParent();
            try (var stream = Files.newInputStream(file)) {
                byte[] bytes = stream.readNBytes(16_385);
                if (bytes.length > 16_384) {
                    throw new IOException("La configuración supera 16 KiB");
                }
                values.load(new StringReader(new String(bytes, StandardCharsets.UTF_8)));
            }
        }
        if (!KEYS.containsAll(values.stringPropertyNames())) {
            throw new IllegalArgumentException("La configuración contiene claves desconocidas");
        }
        double threshold = Double.parseDouble(values.getProperty("yolox.threshold", "0.50"));
        if (!(threshold > 0 && threshold < 1)) {
            throw new IllegalArgumentException("El umbral YOLOX-S debe estar entre 0 y 1");
        }
        var samples = new EnumMap<Component, List<Catalog.Sample>>(Component.class);
        for (var component : Component.values()) {
            samples.put(component, Catalog.configured(component, values.getProperty("samples." + component.name())));
        }
        return new DesktopConfig(path(values, directory, "model.yunet"), path(values, directory, "model.yolox"),
                path(values, directory, "model.figures"), path(values, directory, "model.vosk"),
                path(values, directory, "evidence.dir"), threshold, samples);
    }

    private static Path path(Properties properties, Path directory, String key) {
        var value = properties.getProperty(key, "").strip();
        return value.isEmpty() ? null : directory.resolve(value).normalize();
    }
}
