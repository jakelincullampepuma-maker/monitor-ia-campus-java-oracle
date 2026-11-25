package pe.monitorcampus.dl.desktop;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class SwingLaboratory {
    private SwingLaboratory() {}

    public static void main(String[] args) {
        start(args, null);
    }

    static void start(String[] args, DesktopService.VoiceLoader voice) {
        if (args.length > 1) {
            throw new IllegalArgumentException("Indique solamente la ruta del archivo .properties");
        }
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("El laboratorio visual requiere una sesión de escritorio");
        }
        DesktopConfig config;
        try {
            config = DesktopConfig.read(args.length == 0 ? null : Path.of(args[0]));
        } catch (Exception failure) {
            throw new IllegalArgumentException("Configuración inválida. Revise las claves, rutas y valores del archivo.", failure);
        }
        SwingUtilities.invokeLater(() -> open(config, voice));
    }

    static StudioWindow open(DesktopConfig config, DesktopService.VoiceLoader voice) {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception failure) {
            throw new IllegalStateException("Apariencia Swing no disponible", failure);
        }
        var window = new StudioWindow(config, new DesktopService(config, voice));
        window.setVisible(true);
        return window;
    }
}
