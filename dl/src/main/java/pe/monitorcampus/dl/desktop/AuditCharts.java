package pe.monitorcampus.dl.desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import javax.swing.JPanel;

import static pe.monitorcampus.dl.desktop.StudioTheme.*;

final class AuditCharts {
    private static final Color TEAL = new Color(0, 115, 104);
    private static final Color AMBER = new Color(158, 83, 23);
    private static final Color[] SERIES = {BLUE, TEAL, AMBER};
    private static final String[] LEGEND = {"Ordinarias", "ONNX", "ONNX + voz"};

    record Phase(String label, int ordinary, Integer onnx, Integer combined) {
        Integer value(int series) {
            return switch (series) {
                case 0 -> ordinary;
                case 1 -> onnx;
                case 2 -> combined;
                default -> throw new IllegalArgumentException("Serie desconocida");
            };
        }
    }

    private AuditCharts() {}

    static JPanel panel(java.util.List<Phase> phases, String[] modules, int[] counts) {
        var charts = pair();
        charts.add(section("Evolución de pruebas · F00 a F08", new Chart() {
            @Override
            void draw(Graphics2D g) {
                int left = 35, right = getWidth() - 23, top = 30, bottom = getHeight() - 24;
                g.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                for (int i = 0; i < LEGEND.length; i++) {
                    int x = left + i * 83;
                    g.setColor(SERIES[i]);
                    g.fillRoundRect(x, 10, 9, 7, 4, 4);
                    g.drawString(LEGEND[i], x + 13, 17);
                }
                for (int tick = 0; tick <= 100; tick += 25) {
                    int y = scale(tick, top, bottom);
                    g.setColor(RULE);
                    g.drawLine(left, y, right, y);
                    g.setColor(MUTED);
                    g.drawString(Integer.toString(tick), 8, y + 4);
                }
                for (int i = 0; i < phases.size(); i++) {
                    int x = left + i * (right - left) / (phases.size() - 1);
                    g.drawString(phases.get(i).label(), x - 11, bottom + 16);
                }
                for (int series = 0; series < SERIES.length; series++) {
                    g.setColor(SERIES[series]);
                    g.setStroke(new BasicStroke(2f));
                    boolean continuous = false;
                    int lastX = 0, lastY = 0;
                    for (int i = 0; i < phases.size(); i++) {
                        Integer value = phases.get(i).value(series);
                        if (value == null) {
                            continuous = false;
                            continue;
                        }
                        int x = left + i * (right - left) / (phases.size() - 1);
                        int y = scale(value, top, bottom);
                        if (continuous) {
                            g.drawLine(lastX, lastY, x, y);
                        }
                        g.fillOval(x - 3, y - 3, 6, 6);
                        lastX = x;
                        lastY = y;
                        continuous = true;
                    }
                }
            }
        }));
        charts.add(section("Distribución por módulo · F08", new Chart() {
            @Override
            void draw(Graphics2D g) {
                int left = 83, usable = Math.max(0, getWidth() - left - 42);
                g.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                for (int i = 0; i < modules.length; i++) {
                    int y = 15 + i * 34;
                    g.setColor(MUTED);
                    g.drawString(modules[i], 10, y + 13);
                    g.setColor(RULE);
                    g.fillRoundRect(left, y, usable, 15, 8, 8);
                    int filled = counts[i] == 0 ? 0 : Math.max(3, counts[i] * usable / 105);
                    g.setColor(BLUE);
                    g.fillRoundRect(left, y, filled, 15, 8, 8);
                    g.setColor(INK);
                    g.drawString(Integer.toString(counts[i]), left + usable + 9, y + 13);
                }
            }
        }));
        return charts;
    }

    private static int scale(int value, int top, int bottom) {
        return bottom - value * (bottom - top) / 110;
    }

    private static JPanel section(String title, JComponent chart) {
        var panel = vertical();
        add(panel, label(title, 14, Font.BOLD, INK));
        space(panel, 5);
        chart.setToolTipText(title + ". Los valores también están en la tabla.");
        add(panel, chart);
        return panel;
    }

    private abstract static class Chart extends JComponent {
        Chart() {
            setPreferredSize(new Dimension(300, 158));
        }

        @Override
        protected final void paintComponent(Graphics graphics) {
            var g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(STRIP);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                draw(g);
            } finally {
                g.dispose();
            }
        }

        abstract void draw(Graphics2D g);
    }

    private static final Color STRIP = new Color(241, 246, 253);
}
