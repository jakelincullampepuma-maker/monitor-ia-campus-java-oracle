package pe.monitorcampus.dl.desktop;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.event.WindowEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.*;
import pe.monitorcampus.dl.lab.SyntheticLaboratory.State;
import pe.monitorcampus.dl.lab.VoskLaboratory;

/** Comprobación explícita en escritorio Windows. Las imágenes provienen de la ventana visible. */
public final class VisualProbe {
    private VisualProbe() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("Indique configuración completa, configuración de control y salida");
        }
        var output = Files.createDirectories(Path.of(args[2]));
        var robot = new Robot();
        var observations = new ArrayList<String>();
        observations.add("component,mode,field,value");
        var sizes = new ArrayList<String>();
        sizes.add("window_width,window_height,images,initially_visible,horizontal_scroll");
        var config = DesktopConfig.read(Path.of(args[0]));
        var service = new DesktopService(config, VoskLaboratory::openCatalog);
        StudioWindow frame = onEdt(() -> {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            var window = new StudioWindow(config, service);
            window.setAlwaysOnTop(true);
            window.setVisible(true);
            return window;
        });
        try {
            capture(frame, robot, output, "01-inicio");
            experiment(frame, robot, output, observations, "yunet", "02-yunet", "Detecciones", "1");
            click(frame, "nav-yunet");
            choose(frame, "sample", 3);
            requireCleared(frame, "Inferencia en vivo");
            click(frame, "run");
            waitIdle(frame);
            requireRow(frame, "Detecciones", "0");
            experiment(frame, robot, output, observations, "emoscan", "03-emoscan", "Predicción", "Sonrisa");
            choose(frame, "sample", 3);
            click(frame, "run");
            waitIdle(frame);
            requireRow(frame, "Resultado", "Incorrecto");
            choose(frame, "sample", 4);
            click(frame, "run");
            waitIdle(frame);
            requireRow(frame, "Resultado", "Abstención esperada");
            experiment(frame, robot, output, observations, "yolox_s", "04-yolox", "Verdaderos / falsos positivos", "1 / 0");
            experiment(frame, robot, output, observations, "voice", "05-voz", "Intención", "Consultar cursos");
            click(frame, "play");
            waitIdle(frame);
            observations.add("voice,reproducción,estado," + quote(onEdt(() -> ((JLabel) named(frame, "operation")).getText())));
            click(frame, "stop");
            waitIdle(frame);
            experiment(frame, robot, output, observations, "figures", "06-figuras", "Clase obtenida", "Círculo");
            click(frame, "curves");
            waitIdle(frame);
            onEdt(() -> {
                var viewport = (JScrollPane) named(frame, "content");
                viewport.getVerticalScrollBar().setValue(viewport.getVerticalScrollBar().getMaximum());
                return null;
            });
            capture(frame, robot, output, "06b-curvas-figuras");
            click(frame, "nav-metrics");
            onEdt(() -> {
                var pane = (JScrollPane) named(frame, "content");
                if (pane.getViewport().getViewPosition().y != 0) {
                    throw new IllegalStateException("Métricas conservó el desplazamiento del panel anterior");
                }
                return null;
            });
            capture(frame, robot, output, "07-metricas");
            click(frame, "nav-tech");
            capture(frame, robot, output, "07b-informacion-tecnica");
            click(frame, "nav-yolox_s");
            choose(frame, "mode", 1);
            requireCleared(frame, "Evidencia histórica");
            choose(frame, "sample", 5);
            click(frame, "run");
            waitIdle(frame);
            requireRow(frame, "FN", "Botella");
            snapshotRows(frame, observations, "yolox_s", "histórico");
            capture(frame, robot, output, "09-modo-historico");
            var available = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            var dimensions = new ArrayList<>(List.of(new Dimension(1024, 768), new Dimension(1366, 768)));
            if (available.width > 1366 && available.height > 768) {
                dimensions.add(new Dimension(Math.min(1440, available.width), Math.min(900, available.height)));
            }
            for (var size : dimensions) {
                sizes.add(checkImages(frame, size));
            }
            choose(frame, "mode", 0);
            onEdt(() -> {
                ((AbstractButton) named(frame, "run")).doClick(0);
                if (((AbstractButton) named(frame, "nav-home")).isEnabled()) {
                    throw new IllegalStateException("La navegación quedó activa durante inferencia");
                }
                frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
                if (!((JLabel) named(frame, "operation")).getText().startsWith("Esperando")) {
                    throw new IllegalStateException("El cierre no esperó a la tarea activa");
                }
                return null;
            });
            waitClosed(frame);
            if (service.statuses().stream().anyMatch(status -> status.state() != State.CLOSED)) {
                throw new IllegalStateException("Quedaron sesiones abiertas");
            }
        } finally {
            close(frame);
        }

        var missingConfig = DesktopConfig.read(Path.of(args[1]));
        var control = onEdt(() -> SwingLaboratory.open(missingConfig, VoskLaboratory::openCatalog));
        try {
            onEdt(() -> { control.setAlwaysOnTop(true); return null; });
            click(control, "nav-yunet");
            click(control, "load");
            waitIdle(control);
            String message = onEdt(() -> ((JLabel) named(control, "operation")).getText());
            if (!message.contains("modelo ausente")) {
                throw new IllegalStateException("No se mostró la indisponibilidad de la ruta de control");
            }
            capture(control, robot, output, "08-modelo-indisponible");
            observations.add("yunet,control,estado," + quote(message));
        } finally {
            close(control);
        }
        Files.write(output.resolve("inferencias-interfaz.csv"), observations);
        Files.write(output.resolve("tamanos-ventana.csv"), sizes);
    }

    private static void requireCleared(StudioWindow frame, String mode) throws Exception {
        onEdt(() -> {
            String footer = ((JLabel) named(frame, "operation")).getText();
            if (table(named(frame, "result")) != null || !footer.endsWith(mode)) {
                throw new IllegalStateException("La selección mantuvo un resultado o un mensaje anterior");
            }
            return null;
        });
    }

    private static String checkImages(StudioWindow frame, Dimension size) throws Exception {
        return onEdt(() -> {
            frame.setSize(size);
            frame.setLocationRelativeTo(null);
            frame.validate();
            var pane = (JScrollPane) named(frame, "content");
            var view = pane.getViewport();
            var result = (JComponent) named(frame, "result");
            var images = new ArrayList<JComponent>();
            collectImages(result, images);
            if (images.size() != 2 || pane.getHorizontalScrollBar().isVisible()
                    || view.getView().getWidth() != view.getExtentSize().width) {
                throw new IllegalStateException("Emparejamiento o ancho inesperado de imágenes en " + size);
            }
            boolean initiallyVisible = true;
            for (var image : images) {
                Rectangle bounds = SwingUtilities.convertRectangle(image.getParent(), image.getBounds(), result);
                Rectangle inView = SwingUtilities.convertRectangle(result, bounds, view.getView());
                initiallyVisible &= view.getViewRect().contains(inView);
                image.scrollRectToVisible(new Rectangle(image.getSize()));
                if (!view.getViewRect().contains(inView)) {
                    throw new IllegalStateException("Imagen recortada en " + size);
                }
            }
            return "%d,%d,%d,%b,false".formatted(size.width, size.height, images.size(), initiallyVisible);
        });
    }

    private static void collectImages(Container parent, List<JComponent> images) {
        for (var child : parent.getComponents()) {
            if ("sample-image".equals(child.getName()) && child instanceof JComponent image) {
                images.add(image);
            } else if (child instanceof Container nested) {
                collectImages(nested, images);
            }
        }
    }

    private static void experiment(StudioWindow frame, Robot robot, Path output, List<String> observations,
                                   String name, String file, String field, String expected) throws Exception {
        click(frame, "nav-" + name);
        click(frame, "load");
        waitIdle(frame);
        click(frame, "run");
        waitIdle(frame);
        requireRow(frame, field, expected);
        snapshotRows(frame, observations, name, "en-vivo");
        capture(frame, robot, output, file);
    }

    private static void requireRow(StudioWindow frame, String field, String expected) throws Exception {
        var found = onEdt(() -> table(named(frame, "result")));
        if (found == null || !onEdt(() -> {
            for (int row = 0; row < found.getRowCount(); row++) {
                if (field.equals(found.getValueAt(row, 0)) && expected.equals(found.getValueAt(row, 1))) {
                    return true;
                }
            }
            return false;
        })) {
            throw new IllegalStateException("No se encontró el resultado " + field + " " + expected
                    + " · " + onEdt(() -> ((JLabel) named(frame, "operation")).getText()));
        }
    }

    private static void snapshotRows(StudioWindow frame, List<String> out, String component, String mode) throws Exception {
        onEdt(() -> {
            var table = table(named(frame, "result"));
            for (int row = 0; row < table.getRowCount(); row++) {
                out.add(String.join(",", component, mode, quote(table.getValueAt(row, 0).toString()),
                        quote(table.getValueAt(row, 1).toString())));
            }
            return null;
        });
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static void capture(StudioWindow frame, Robot robot, Path output, String name) throws Exception {
        robot.waitForIdle();
        Thread.sleep(350);
        var bounds = onEdt(() -> {
            var visible = frame.getContentPane();
            return new Rectangle(visible.getLocationOnScreen(), visible.getSize());
        });
        Toolkit.getDefaultToolkit().sync();
        ImageIO.write(robot.createScreenCapture(bounds), "PNG", output.resolve(name + ".png").toFile());
        System.out.println("Captura real: " + name);
    }

    private static void click(StudioWindow frame, String name) throws Exception {
        onEdt(() -> {
            var button = (AbstractButton) named(frame, name);
            if (!button.isEnabled()) {
                throw new IllegalStateException("Acción no disponible: " + name);
            }
            button.doClick(0);
            return null;
        });
    }

    private static void choose(StudioWindow frame, String name, int index) throws Exception {
        onEdt(() -> { ((JComboBox<?>) named(frame, name)).setSelectedIndex(index); return null; });
    }

    private static void waitIdle(StudioWindow frame) throws Exception {
        for (int attempt = 0; attempt < 150; attempt++) {
            if (onEdt(() -> ((AbstractButton) named(frame, "nav-home")).isEnabled())) {
                return;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("La operación no regresó a estado disponible");
    }

    private static void close(StudioWindow frame) throws Exception {
        if (onEdt(frame::isDisplayable)) {
            onEdt(() -> { frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)); return null; });
        }
        waitClosed(frame);
    }

    private static void waitClosed(StudioWindow window) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            if (!onEdt(window::isDisplayable)) {
                return;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("No se cerró la ventana");
    }

    private static Component named(Component current, String name) {
        if (name.equals(current.getName())) {
            return current;
        }
        if (current instanceof Container container) {
            for (var child : container.getComponents()) {
                var match = named(child, name);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }

    private static JTable table(Component current) {
        if (current instanceof JTable table) {
            return table;
        }
        if (current instanceof Container container) {
            for (var child : container.getComponents()) {
                var table = table(child);
                if (table != null) {
                    return table;
                }
            }
        }
        return null;
    }

    private static <T> T onEdt(Callable<T> code) throws Exception {
        var task = new FutureTask<>(code);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
