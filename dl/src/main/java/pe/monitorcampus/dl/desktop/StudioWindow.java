package pe.monitorcampus.dl.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

import static pe.monitorcampus.dl.desktop.Presentation.*;
import static pe.monitorcampus.dl.desktop.StudioTheme.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

final class StudioWindow extends JFrame {
    private final DesktopConfig config;
    private final DesktopService service;
    private final TaskState tasks = new TaskState();
    private final EnumMap<Component, Status> statuses = new EnumMap<>(Component.class);
    private final List<AbstractButton> navigation = new ArrayList<>();
    private final List<JComponent> actions = new ArrayList<>();
    private final JPanel content = scrollingColumn();
    private final JPanel page = new JPanel(new BorderLayout());
    private final JLabel operation = label("Laboratorio local · solo muestras sintéticas", 13, Font.PLAIN, MUTED);
    private final JProgressBar progress = new JProgressBar();
    private final ButtonGroup navigationGroup = new ButtonGroup();
    private JScrollPane viewport;
    private Component selection;
    private Mode mode = Mode.LIVE;
    private JPanel result;
    private JLabel state;
    private JButton run;
    private JButton load;
    private JButton unload;
    private String pageTitle;

    StudioWindow(DesktopConfig config, DesktopService service) {
        super("MONITOR IA CAMPUS 3.0 — LABORATORIO DE DEEP LEARNING");
        this.config = config;
        this.service = service;
        operation.setName("operation");
        service.statuses().forEach(item -> statuses.put(item.component(), item));
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(810, 630));
        var bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1390, bounds.width), Math.min(890, bounds.height));
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                closeWindow();
            }
        });

        var shell = new JPanel(new BorderLayout());
        shell.add(sidebar(), BorderLayout.WEST);
        shell.add(page, BorderLayout.CENTER);
        page.setBackground(CANVAS);
        page.add(header(), BorderLayout.NORTH);
        page.add(footer(), BorderLayout.SOUTH);
        setContentPane(shell);
        navigation.getFirst().setSelected(true);
        home();
    }

    private JPanel sidebar() {
        var side = vertical();
        side.setOpaque(true);
        side.setBackground(SIDEBAR);
        side.setPreferredSize(new Dimension(208, 610));
        side.setBorder(new EmptyBorder(27, 15, 20, 15));
        StudioTheme.add(side, label("MONITOR IA", 25, Font.BOLD, WHITE));
        StudioTheme.add(side, label("CAMPUS 3.0", 16, Font.BOLD, new Color(153, 198, 255)));
        space(side, 24);
        StudioTheme.add(side, label("LABORATORIO DEEP LEARNING", 11, Font.BOLD, new Color(189, 215, 250)));
        space(side, 11);
        nav(side, "Inicio", "nav-home", '1', this::home);
        nav(side, "Detección facial", "nav-yunet", '2', () -> experiment(Component.YUNET));
        nav(side, "EmoScan", "nav-emoscan", '3', () -> experiment(Component.EMOSCAN));
        nav(side, "Detección de objetos", "nav-yolox_s", '4', () -> experiment(Component.YOLOX_S));
        nav(side, "Reconocimiento de voz", "nav-voice", '5', () -> experiment(Component.VOICE));
        nav(side, "Red neuronal de figuras", "nav-figures", '6', () -> experiment(Component.FIGURES));
        space(side, 14);
        nav(side, "Métricas y resultados", "nav-metrics", '7', this::metrics);
        nav(side, "Información técnica", "nav-tech", '8', this::technical);
        side.add(Box.createVerticalGlue());
        StudioTheme.add(side, label("Fabián  ·  Integrante I3", 13, Font.BOLD, WHITE));
        StudioTheme.add(side, label("Monitor IA Campus", 12, Font.PLAIN, new Color(189, 215, 250)));
        return side;
    }

    private void nav(JPanel target, String title, String name, int mnemonic, Runnable navigate) {
        var item = new JToggleButton(title);
        item.setName(name);
        item.setMnemonic(mnemonic);
        item.setHorizontalAlignment(SwingConstants.LEFT);
        item.setBorder(new EmptyBorder(8, 11, 8, 11));
        item.setForeground(WHITE);
        item.setFont(new Font("Segoe UI", Font.BOLD, 13));
        item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35));
        item.setOpaque(true);
        item.setContentAreaFilled(false);
        item.setBackground(new Color(34, 77, 130));
        item.getModel().addChangeListener(event -> {
            item.setOpaque(item.isSelected() || item.getModel().isRollover());
            item.setBackground(item.isSelected() ? new Color(36, 82, 142) : new Color(28, 57, 97));
        });
        item.setRolloverEnabled(true);
        item.setOpaque(false);
        item.addActionListener(event -> {
            if (!tasks.locked()) {
                navigate.run();
            }
        });
        navigationGroup.add(item);
        navigation.add(item);
        StudioTheme.add(target, item);
        space(target, 3);
    }

    private JPanel header() {
        var header = new JPanel(new BorderLayout());
        header.setBackground(WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, RULE),
                new EmptyBorder(12, 20, 12, 20)));
        header.add(label("Laboratorio de Deep Learning", 19, Font.BOLD, INK), BorderLayout.WEST);
        header.add(label("SOLO MUESTRAS SINTÉTICAS", 11, Font.BOLD, BLUE), BorderLayout.EAST);
        return header;
    }

    private JPanel footer() {
        var footer = new JPanel(new BorderLayout(12, 0));
        footer.setBackground(WHITE);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, RULE),
                new EmptyBorder(6, 20, 6, 20)));
        progress.setPreferredSize(new Dimension(124, 9));
        progress.setForeground(BLUE);
        progress.setBackground(SOFT_BLUE);
        progress.setIndeterminate(true);
        progress.setVisible(false);
        progress.getAccessibleContext().setAccessibleName("Procesamiento");
        footer.add(operation, BorderLayout.CENTER);
        footer.add(progress, BorderLayout.EAST);
        return footer;
    }

    private void beginPage(String title, String description) {
        selection = null;
        pageTitle = title;
        operation.setText(title);
        actions.clear();
        state = null;
        content.removeAll();
        content.setBorder(new EmptyBorder(15, 20, 18, 20));
        StudioTheme.add(content, label(title, 28, Font.BOLD, INK));
        space(content, 2);
        StudioTheme.add(content, text(description));
        space(content, 10);
        if (viewport != null) {
            page.remove(viewport);
        }
        viewport = new JScrollPane(content, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        viewport.setName("content");
        viewport.getVerticalScrollBar().setUnitIncrement(20);
        viewport.setBorder(null);
        viewport.getViewport().setBackground(CANVAS);
        page.add(viewport, BorderLayout.CENTER);
    }

    private void finishPage() {
        content.add(Box.createVerticalGlue());
        page.revalidate();
        page.repaint();
        var pane = viewport;
        pane.getViewport().setViewPosition(new java.awt.Point());
        SwingUtilities.invokeLater(() -> {
            if (viewport == pane) {
                pane.getViewport().setViewPosition(new java.awt.Point());
            }
        });
    }

    private void home() {
        beginPage("Inicio", "Explore los experimentos con muestras sintéticas. Las cifras de auditoría corresponden a D8.");
        var indicators = pair();
        indicators.add(indicator("5", "Componentes experimentales", "Visión, voz y figuras"));
        indicators.add(indicator(MetricPanels.COMBINED_D8, "Pruebas aprobadas", "Auditoría D8 · ambos perfiles"));
        indicators.add(indicator(MetricPanels.STABILITY_D8, "Inferencias de estabilidad", "Ensayo histórico · auditoría D8"));
        StudioTheme.add(content, indicators);
        space(content, 10);

        var engines = card();
        StudioTheme.add(engines, label("Disponibilidad de los experimentos", 18, Font.BOLD, INK));
        space(engines, 8);
        var rows = statuses.values().stream().map(item -> new String[] {
                Presentation.name(item.component()), item.engine(), stateText(item)}).toList();
        StudioTheme.add(engines, table("Estado de los motores", new String[] {"Componente", "Motor", "Estado local"}, rows, 5));
        StudioTheme.add(content, engines);
        space(content, 10);

        var access = card();
        StudioTheme.add(access, label("Abrir un experimento", 18, Font.BOLD, INK));
        space(access, 6);
        var shortcuts = new JPanel(new GridLayout(0, 2, 8, 6));
        shortcuts.setOpaque(false);
        for (Component component : Component.values()) {
            var button = button(switch (component) {
                case YUNET -> "Detección facial · YuNet";
                case EMOSCAN -> "Expresiones dibujadas · EmoScan";
                case YOLOX_S -> "Detección de objetos · YOLOX-S";
                case VOICE -> "Comandos de voz · Vosk";
                case FIGURES -> "Red neuronal de figuras";
            }, 0, false);
            button.addActionListener(event -> navigation.get(component.ordinal() + 1).doClick());
            actions.add(button);
            shortcuts.add(button);
        }
        StudioTheme.add(access, shortcuts);
        StudioTheme.add(content, access);
        space(content, 7);
        StudioTheme.add(content, label("Entorno · Java " + Runtime.version().feature() + " ("
                + Runtime.version() + ") · " + System.getProperty("java.vendor"), 12, Font.PLAIN, MUTED));
        finishPage();
    }

    private static JPanel indicator(String value, String title, String note) {
        var tile = card();
        StudioTheme.add(tile, label(value, 30, Font.BOLD, BLUE));
        space(tile, 2);
        StudioTheme.add(tile, label(title, 14, Font.BOLD, INK));
        space(tile, 4);
        StudioTheme.add(tile, text(note));
        return tile;
    }

    private void experiment(Component component) {
        beginPage(Presentation.name(component), limits(component));
        selection = component;
        var controls = compactCard();
        var top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.setOpaque(false);
        state = label("", 13, Font.BOLD, BLUE);
        state.getAccessibleContext().setAccessibleName("Estado de disponibilidad");
        StudioTheme.add(controls, state);
        space(controls, 5);
        var modes = combo(Mode.values());
        modes.setName("mode");
        modes.setSelectedItem(mode);
        var samples = combo(config.samples().get(component).toArray(Catalog.Sample[]::new));
        samples.setName("sample");
        samples.setPrototypeDisplayValue(new Catalog.Sample("", "Ilustración de ensayo predefinida", "", ""));
        top.add(field("Modo", modes));
        top.add(field("Muestra", samples));
        StudioTheme.add(controls, top);
        space(controls, 5);
        var buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.setOpaque(false);
        load = action(buttons, component == Component.EMOSCAN ? "Preparar" : "Cargar", "load", 'C', false,
                () -> task("Preparando el componente…", () -> service.open(component), this::statusChanged));
        unload = action(buttons, "Liberar", "unload", 'L', false,
                () -> task("Liberando la sesión…", () -> service.unload(component), this::statusChanged));
        run = action(buttons, "Ejecutar", "run", 'E', true, () -> {
            Mode used = mode;
            Catalog.Sample sample = (Catalog.Sample) samples.getSelectedItem();
            clearResult(used, "Procesando la muestra seleccionada…");
            task(used == Mode.LIVE ? "Ejecutando inferencia…" : "Verificando evidencia…",
                    () -> service.run(used, component, sample), this::showResult);
        });
        actions.add(modes);
        actions.add(samples);
        if (component == Component.VOICE) {
            action(buttons, "Reproducir WAV", "play", 'R', false, () -> {
                var sample = (Catalog.Sample) samples.getSelectedItem();
                task("Abriendo audio local…", () -> { service.play(sample.id()); return "Reproduciendo muestra sintética"; },
                        operation::setText);
            });
            action(buttons, "Detener", "stop", 'D', false,
                    () -> task("Deteniendo audio…", () -> { service.stopAudio(); return "Reproducción detenida"; }, operation::setText));
        }
        StudioTheme.add(controls, buttons);
        StudioTheme.add(content, controls);
        space(content, 9);
        result = compactCard();
        result.setName("result");
        StudioTheme.add(content, result);
        space(content, 9);
        StudioTheme.add(content, MetricPanels.context(component));
        if (component == Component.FIGURES) {
            space(content, 12);
            var curveCard = card();
            StudioTheme.add(curveCard, label("Curvas de entrenamiento verificadas · D6", 16, Font.BOLD, INK));
            var row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 3));
            row.setOpaque(false);
            var graph = vertical();
            action(row, "Ver curvas históricas", "curves", 'V', false,
                    () -> task("Verificando tabla de épocas…", () -> service.history().curves(),
                            epochs -> {
                                graph.removeAll();
                                StudioTheme.add(graph, MetricPanels.curves(epochs));
                                graph.revalidate();
                                graph.repaint();
                                operation.setText("Curvas D6 · evidencia histórica");
                            }, () -> operation.setText("Curvas históricas indisponibles · revise evidence.dir.")));
            StudioTheme.add(curveCard, row);
            StudioTheme.add(curveCard, graph);
            StudioTheme.add(content, curveCard);
        }
        modes.addActionListener(event -> {
            mode = (Mode) modes.getSelectedItem();
            resetSelection();
            refreshControls();
        });
        samples.addActionListener(event -> resetSelection());
        resetSelection();
        refreshControls();
        finishPage();
    }

    private void resetSelection() {
        operation.setText(pageTitle + " · " + mode.title);
        clearResult(mode, instruction());
    }

    private static JPanel field(String name, JComponent input) {
        var panel = vertical();
        var label = label(name, 12, Font.BOLD, MUTED);
        label.setLabelFor(input);
        StudioTheme.add(panel, label);
        StudioTheme.add(panel, input);
        return panel;
    }

    private JButton action(JPanel parent, String text, String name, int key, boolean primary, Runnable execute) {
        var button = button(text, key, primary);
        button.setName(name);
        button.addActionListener(event -> execute.run());
        parent.add(button);
        actions.add(button);
        return button;
    }

    private String instruction() {
        if (mode == Mode.HISTORY) {
            return "Seleccione una muestra y pulse Consultar. La consulta verifica el archivo local sin abrir el motor.";
        }
        if (selection == Component.VOICE && !service.voiceProfile()) {
            return "El perfil voice-cpu está fuera de esta ejecución. Puede consultar evidencias históricas.";
        }
        if (statuses.get(selection).state() == State.READY) {
            return "Sesión lista. Seleccione la muestra y pulse Ejecutar.";
        }
        return "Cargue el componente de forma explícita y ejecute la muestra seleccionada.";
    }

    private void clearResult(Mode selectedMode, String message) {
        result.removeAll();
        StudioTheme.add(result, label(selectedMode.title, 13, Font.BOLD, BLUE));
        space(result, 4);
        StudioTheme.add(result, text(message));
        result.revalidate();
        result.repaint();
    }

    private void showResult(Result report) {
        result.removeAll();
        StudioTheme.add(result, label(report.mode().title, 13, Font.BOLD, BLUE));
        StudioTheme.add(result, label(report.title(), 20, Font.BOLD, report.rows().isEmpty() ? ALERT : INK));
        StudioTheme.add(result, text(report.message()));
        var metrics = report.indicators();
        if (!metrics.isEmpty()) {
            space(result, 7);
            var tiles = pair();
            for (var metric : metrics) {
                var tile = compactCard();
                StudioTheme.add(tile, label(metric.field(), 11, Font.BOLD, MUTED));
                StudioTheme.add(tile, label(metric.value(), 16, Font.BOLD, BLUE));
                tiles.add(tile);
            }
            StudioTheme.add(result, tiles);
        }
        if (report.original() != null) {
            space(result, 7);
            var images = pair();
            images.add(picture(report.mode() == Mode.HISTORY && report.annotated() == null ? "Tarjeta histórica" : "Entrada sintética",
                    report.original()));
            if (report.annotated() != null) {
                images.add(picture("Detecciones", report.annotated()));
            }
            StudioTheme.add(result, images);
        }
        if (!report.rows().isEmpty()) {
            space(result, 7);
            StudioTheme.add(result, table("Resultado de la muestra", new String[] {"Medida", "Valor"},
                    report.rows().stream().map(row -> new String[] {row.field(), row.value()}).toList(), 8));
        }
        result.revalidate();
        result.repaint();
        operation.setText(report.message());
    }

    private static JPanel picture(String title, java.awt.image.BufferedImage picture) {
        var panel = vertical();
        StudioTheme.add(panel, label(title, 13, Font.BOLD, MUTED));
        space(panel, 5);
        StudioTheme.add(panel, image(title, picture));
        return panel;
    }

    private void statusChanged(Status status) {
        statuses.put(status.component(), status);
        operation.setText(stateText(status));
        if (status.issue() != Issue.NONE) {
            showResult(Result.failure(mode, stateText(status) + ". Compruebe la ruta y la integridad del modelo, "
                    + "y reintente con Cargar. Si cambió el archivo de configuración, vuelva a abrir la aplicación. "
                    + "Para consultar resultados previos, seleccione Evidencia histórica."));
            operation.setText(stateText(status));
        } else {
            clearResult(mode, status.state() == State.READY ? "Sesión lista. Pulse Ejecutar para procesar una muestra." : instruction());
        }
    }

    private String stateText(Status item) {
        if (item.component() == Component.VOICE && !service.voiceProfile()) {
            return "Indisponible · perfil de voz deshabilitado";
        }
        if (item.issue() != Issue.NONE) {
            return switch (item.issue()) {
                case MISSING_RESOURCE -> "Indisponible · archivo o carpeta del modelo ausente";
                case INVALID_RESOURCE -> "Indisponible · integridad o formato del modelo inválido";
                case INVALID_CONFIGURATION -> "Indisponible · revise la configuración local";
                case ENGINE_UNAVAILABLE -> "Indisponible · falta el perfil o motor nativo";
                case CLOSE_ERROR -> "Cierre con error · reinicie el laboratorio antes de reabrir";
                default -> "Indisponible · fallo en la preparación del componente";
            };
        }
        return switch (item.state()) {
            case NOT_LOADED -> "Pendiente de carga";
            case READY -> "Listo · sesión experimental";
            case UNAVAILABLE -> "Indisponible";
            case CLOSED -> "Sesión liberada";
        };
    }

    private void refreshControls() {
        boolean idle = !tasks.locked();
        navigation.forEach(button -> button.setEnabled(idle));
        actions.forEach(component -> component.setEnabled(idle));
        progress.setVisible(!idle);
        if (selection != null) {
            var current = statuses.get(selection);
            state.setText(stateText(current) + "  /  " + current.engine());
            state.setForeground(current.state() == State.READY ? OK : current.state() == State.UNAVAILABLE ? ALERT : BLUE);
            boolean live = mode == Mode.LIVE;
            boolean available = selection != Component.VOICE || service.voiceProfile();
            run.setText(live ? "Ejecutar" : "Consultar");
            load.setEnabled(idle && live && available && current.state() != State.READY && current.issue() != Issue.CLOSE_ERROR);
            unload.setEnabled(idle && live && current.state() == State.READY);
            run.setEnabled(idle && (!live || current.state() == State.READY));
        }
    }

    private <T> void task(String message, Callable<T> execute, Consumer<T> finished) {
        task(message, execute, finished, () -> {
            String error = "La operación no pudo completarse. Revise los recursos locales.";
            if (selection != null) {
                showResult(Result.failure(mode, error));
            } else {
                operation.setText(error);
            }
        });
    }

    private <T> void task(String message, Callable<T> execute, Consumer<T> finished, Runnable onFailure) {
        if (!tasks.start()) {
            return;
        }
        operation.setText(message);
        refreshControls();
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return execute.call();
            }

            @Override
            protected void done() {
                if (!tasks.closing()) {
                    try {
                        finished.accept(get());
                    } catch (Exception failure) {
                        onFailure.run();
                    }
                }
                if (tasks.complete()) {
                    releaseWindow();
                } else {
                    refreshControls();
                }
            }
        }.execute();
    }

    private void closeWindow() {
        switch (tasks.requestClose()) {
            case START -> releaseWindow();
            case DEFER -> {
                operation.setText("Esperando a que termine la operación para cerrar…");
                refreshControls();
            }
            case ALREADY -> { }
        }
    }

    private void releaseWindow() {
        operation.setText("Liberando sesiones y audio…");
        refreshControls();
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                service.close();
                return null;
            }

            @Override
            protected void done() {
                dispose();
            }
        }.execute();
    }

    private void metrics() {
        beginPage("Métricas y resultados", "Registros verificados de F00 a F08. Cada medición corresponde a su carga de trabajo.");
        StudioTheme.add(content, MetricPanels.overview());
        finishPage();
    }

    private void technical() {
        beginPage("Información técnica", "Fabián · I3 · Módulo de Deep Learning de Monitor IA Campus 3.0");
        var technical = card();
        StudioTheme.add(technical, label("Arquitectura, motores y licencias", 18, Font.BOLD, INK));
        space(technical, 8);
        StudioTheme.add(technical, table("Motores y licencias", new String[] {"Componente", "Versión o licencia"},
                List.of(new String[] {"Java y Swing", Runtime.version().toString()},
                        new String[] {"DJL", "0.40.0 · Apache-2.0"},
                        new String[] {"ONNX Runtime CPU", "1.21.1 · MIT"},
                        new String[] {"Vosk y modelo español", "0.3.45 / es-0.42 · Apache-2.0"},
                        new String[] {"JNA", "5.18.1 · Apache-2.0 o LGPL-2.1-or-later"},
                        new String[] {"YuNet / YOLOX-S", "2023mar MIT / 2022nov Apache-2.0"},
                        new String[] {"EmoScan / Figuras", "Corpus procedurales y pesos propios"}), 7));
        StudioTheme.add(content, technical);
        space(content, 12);
        var scope = card();
        StudioTheme.add(scope, label("Integración y límites", 18, Font.BOLD, INK));
        StudioTheme.add(scope, text("Swing → control de tareas → SyntheticLaboratory → adaptadores CPU. El módulo dl depende de application para ModelAvailability y conserva activated=false."));
        space(scope, 8);
        StudioTheme.add(scope, text("I3 mantiene los motores, los ensayos y las evidencias. I1 debe aprobar el puerto en application, la composición con Spring Boot y cualquier transporte o autorización."));
        space(scope, 8);
        StudioTheme.add(scope, text("Identificación facial y prueba de vida son contratos experimentales sin implementación operativa. El laboratorio no captura imágenes ni sonido y no utiliza datos académicos."));
        space(scope, 8);
        StudioTheme.add(scope, text("Figuras se entrenó en Java. DJL/ONNX ejecuta la inferencia. Quedan pendientes el entrenamiento directo con DJL, las pruebas en otros equipos y la integración efectiva con I1."));
        StudioTheme.add(content, scope);
        finishPage();
    }
}
