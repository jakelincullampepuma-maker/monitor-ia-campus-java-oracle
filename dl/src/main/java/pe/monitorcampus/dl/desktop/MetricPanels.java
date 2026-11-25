package pe.monitorcampus.dl.desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JPanel;
import static pe.monitorcampus.dl.desktop.StudioTheme.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Component;

final class MetricPanels {
    static final int COMBINED_D8_COUNT = 105;
    static final String COMBINED_D8 = Integer.toString(COMBINED_D8_COUNT);
    static final String STABILITY_D8 = "1 080";
    private static final List<AuditCharts.Phase> PHASES = List.of(
            new AuditCharts.Phase("F00", 8, null, null),
            new AuditCharts.Phase("F01", 30, null, null),
            new AuditCharts.Phase("F02", 33, 37, null),
            new AuditCharts.Phase("F03", 41, 48, null),
            new AuditCharts.Phase("F04", 50, 57, null),
            new AuditCharts.Phase("F05", 60, 70, null),
            new AuditCharts.Phase("F06", 70, 82, 84),
            new AuditCharts.Phase("F07", 78, 92, 96),
            new AuditCharts.Phase("F08", 86, 100, COMBINED_D8_COUNT));
    private static final String[] MODULES = {"contracts", "domain", "application", "dl"};
    private static final int[] F08_MODULE_TESTS = {2, 6, 0, 97};

    private MetricPanels() {}

    static JPanel overview() {
        var column = vertical();
        var tests = card();
        add(tests, label("Evolución de pruebas verificadas", 18, Font.BOLD, INK));
        add(tests, text("F08 registró 86 pruebas ordinarias, 100 con ONNX y 105 con ambos perfiles. "
                + "El ensayo de estabilidad registró " + STABILITY_D8 + " inferencias. Los perfiles incluyen las pruebas ordinarias."));
        space(tests, 9);
        add(tests, AuditCharts.panel(PHASES, MODULES, F08_MODULE_TESTS));
        space(tests, 5);
        add(tests, text("F00 se comprobó en la copia aislada de la línea base. En F08, 97 de las 105 pruebas combinadas pertenecen a dl."));
        space(tests, 9);
        add(tests, table("Evolución histórica de pruebas", new String[] {"Fase", "Ordinarias", "ONNX", "ONNX + voz"},
                PHASES.stream().map(phase -> new String[] {phase.label(), shown(phase.ordinary()),
                        shown(phase.onnx()), shown(phase.combined())}).toList(), 9));
        add(column, tests);
        space(column, 12);
        var quality = card();
        add(quality, label("Calidad experimental por conjunto", 18, Font.BOLD, INK));
        space(quality, 8);
        add(quality, table("Resultados históricos", new String[] {"Experimento", "Medición publicada"},
                List.of(new String[] {"D2 · test_add", "60 elementos · concordancia exacta en la muestra"},
                        new String[] {"D3 · YuNet", "3 VP · 0 FP · 1 FN · recall 75 % a IoU 0,50"},
                        new String[] {"D4 · EmoScan", "69/81 (85,19 %) · regla 60/81 (74,07 %)"},
                        new String[] {"D5 · YOLOX-S", "Precisión 100 % · recall 70 % · F1 82,35 %"},
                        new String[] {"D6 · Vosk", "12/12 comandos · 5 abstenciones · WER 4/43 (9,30 %)"},
                        new String[] {"D6 · Figuras", "72/72 · comparador 62/72 · 6 controles ambiguos aparte"},
                        new String[] {"D7 · Integración", "5 sesiones ejecutadas y cerradas · control de aislamiento"}), 7));
        add(column, quality);
        space(column, 12);
        var perf = card();
        add(perf, label("Latencia y memoria publicadas", 18, Font.BOLD, INK));
        add(perf, text("D3–D6 usaron 100 repeticiones calientes por experimento. El p95 es la muestra 95 ordenada. Heap y memoria virtual comprometida miden la JVM y su proceso en puntos de cada ensayo. Las cargas de trabajo son diferentes."));
        space(perf, 8);
        add(perf, table("Rendimiento histórico en CPU", new String[] {"Experimento", "p95", "Heap / virtual comprometida"},
                List.of(new String[] {"D3 · YuNet", "19,977 ms", "118,999 / 638,336 MiB"},
                        new String[] {"D4 · EmoScan", "0,0632 ms", "13,782 / 520,484 MiB"},
                        new String[] {"D5 · YOLOX-S", "270,819 ms", "177,355 / 734,152 MiB"},
                        new String[] {"D6 · Vosk", "74,440 ms", "25,708 / 990,945 MiB"},
                        new String[] {"D6 · Figuras", "0,3799 ms", "6,591 / 530,344 MiB"}), 5));
        add(column, perf);
        return column;
    }

    private static String shown(Integer value) {
        return value == null ? "—" : value.toString();
    }

    static JPanel context(Component component) {
        var panel = card();
        add(panel, label("Evaluación histórica", 16, Font.BOLD, INK));
        switch (component) {
            case EMOSCAN -> {
                add(panel, text("D4 · Red 69/81 (85,19 %) · regla geométrica 60/81 (74,07 %). Filas de referencia, columnas de predicción."));
                space(panel, 7);
                var matrices = pair();
                matrices.add(matrix("Red neuronal", new String[] {"", "Sonrisa", "Ceño", "Neutro", "Abst."}, List.of(
                        new String[] {"Sonrisa", "21", "0", "6", "0"}, new String[] {"Ceño", "0", "21", "4", "2"},
                        new String[] {"Neutro", "0", "0", "27", "0"}, new String[] {"Control", "0", "0", "0", "12"})));
                matrices.add(matrix("Regla geométrica", new String[] {"", "Sonrisa", "Ceño", "Neutro", "Abst."}, List.of(
                        new String[] {"Sonrisa", "21", "0", "6", "0"}, new String[] {"Ceño", "0", "12", "15", "0"},
                        new String[] {"Neutro", "0", "0", "27", "0"}, new String[] {"Control", "0", "0", "0", "12"})));
                add(panel, matrices);
            }
            case FIGURES -> {
                add(panel, text("D6 · Red 72/72 · comparador 62/72 · 6 casos ambiguos excluidos. Filas de referencia, columnas de predicción."));
                space(panel, 7);
                var matrices = pair();
                matrices.add(matrix("Red DJL/ONNX", new String[] {"", "Círculo", "Triángulo", "Cuadrado"}, List.of(
                        new String[] {"Círculo", "24", "0", "0"}, new String[] {"Triángulo", "0", "24", "0"},
                        new String[] {"Cuadrado", "0", "0", "24"})));
                matrices.add(matrix("Prototipos", new String[] {"", "Círculo", "Triángulo", "Cuadrado"}, List.of(
                        new String[] {"Círculo", "24", "0", "0"}, new String[] {"Triángulo", "0", "21", "3"},
                        new String[] {"Cuadrado", "7", "0", "17"})));
                add(panel, matrices);
            }
            case VOICE -> add(panel, text("D6 · 12 comandos correctos de 12 · cinco abstenciones de control · WER 4/43 (9,30 %)."));
            case YUNET -> add(panel, text("D3 · Cuatro escenas y cuatro referencias. 3 VP, 0 FP y 1 FN. IoU mínimo de 0,50."));
            case YOLOX_S -> add(panel, text("D5 · Ocho escenas, diez referencias. 7 VP, 0 FP y 3 FN. Precisión 100 %, recall 70 %, F1 82,35 %."));
        }
        return panel;
    }

    private static JPanel matrix(String title, String[] columns, List<String[]> rows) {
        var panel = vertical();
        add(panel, label(title, 13, Font.BOLD, MUTED));
        space(panel, 5);
        add(panel, table(title, columns, rows, 4));
        return panel;
    }

    static JPanel curves(List<double[]> epochs) {
        var panel = new JPanel(new GridLayout(1, 2, 12, 0));
        panel.setOpaque(false);
        panel.add(new Curve(epochs, 1, "Pérdida", false));
        panel.add(new Curve(epochs, 3, "Exactitud", true));
        return panel;
    }

    private static final class Curve extends JComponent {
        private static final Color VALIDATION = new Color(0, 119, 102);
        private final List<double[]> epochs;
        private final int index;
        private final String title;
        private final boolean accuracy;

        Curve(List<double[]> epochs, int index, String title, boolean accuracy) {
            this.epochs = epochs;
            this.index = index;
            this.title = title;
            this.accuracy = accuracy;
            setPreferredSize(new Dimension(300, 196));
            setToolTipText(title + " · entrenamiento y validación de D6 por época");
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            var g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(CANVAS);
                g.fillRect(0, 0, getWidth(), getHeight());
                int left = 43, right = getWidth() - 15, top = 36, bottom = getHeight() - 35;
                double max = accuracy ? 1 : epochs.stream().mapToDouble(row -> Math.max(row[index], row[index + 1])).max().orElse(1);
                g.setFont(new Font("Segoe UI", Font.BOLD, 13));
                g.setColor(INK);
                g.drawString(title + " por época", 12, 22);
                g.setFont(new Font("Segoe UI", Font.PLAIN, 10));
                for (int i = 0; i <= 4; i++) {
                    int y = bottom - (bottom - top) * i / 4;
                    g.setColor(RULE);
                    g.drawLine(left, y, right, y);
                    g.setColor(MUTED);
                    g.drawString(Presentation.format(max * i / 4, 2), 8, y + 4);
                }
                g.setStroke(new BasicStroke(2.0f));
                series(g, BLUE, index, left, right, top, bottom, max);
                series(g, VALIDATION, index + 1, left, right, top, bottom, max);
                g.setColor(MUTED);
                g.drawString("1", left, bottom + 13);
                g.drawString(Integer.toString(epochs.size()), right - 10, bottom + 13);
                g.setColor(BLUE);
                g.drawString("Entrenamiento", left, bottom + 27);
                g.setColor(VALIDATION);
                g.drawString("Validación", left + 95, bottom + 27);
            } finally {
                g.dispose();
            }
        }

        private void series(Graphics2D g, Color color, int field, int left, int right, int top, int bottom, double max) {
            g.setColor(color);
            double lastEpoch = epochs.getLast()[0];
            var path = new java.awt.geom.Path2D.Double();
            for (int i = 0; i < epochs.size(); i++) {
                var row = epochs.get(i);
                double x = left + (right - left) * (row[0] - 1) / Math.max(1, lastEpoch - 1);
                double y = bottom - (bottom - top) * row[field] / max;
                if (i == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }
            g.draw(path);
        }
    }
}
