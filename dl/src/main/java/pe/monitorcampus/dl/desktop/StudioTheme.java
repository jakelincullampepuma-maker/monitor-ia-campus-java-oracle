package pe.monitorcampus.dl.desktop;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

final class StudioTheme {
    static final Color INK = new Color(20, 36, 57);
    static final Color MUTED = new Color(70, 91, 114);
    static final Color BLUE = new Color(20, 80, 171);
    static final Color CANVAS = new Color(238, 244, 251);
    static final Color RULE = new Color(208, 220, 234);
    static final Color SIDEBAR = new Color(14, 35, 65);
    static final Color SOFT_BLUE = new Color(227, 239, 255);
    static final Color OK = new Color(0, 102, 72);
    static final Color ALERT = new Color(144, 55, 16);
    static final Color WHITE = Color.WHITE;
    private static final Color FOCUS = new Color(17, 111, 220);
    private static final Color DISABLED = new Color(94, 110, 131);
    private static final Color STRIPE = new Color(246, 249, 254);

    private StudioTheme() {}

    static JLabel label(String text, int size, int style, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", style, size));
        label.setForeground(color);
        return label;
    }

    static JPanel vertical() {
        return vertical(new JPanel());
    }

    static JPanel scrollingColumn() {
        return vertical(new ViewColumn());
    }

    private static JPanel vertical(JPanel panel) {
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    static JPanel card() {
        return card(new EmptyBorder(13, 15, 13, 15));
    }

    static JPanel compactCard() {
        return card(new EmptyBorder(9, 12, 9, 12));
    }

    private static JPanel card(EmptyBorder padding) {
        var card = vertical();
        card.setOpaque(true);
        card.setBackground(WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(RULE, 1, true),
                padding));
        return card;
    }

    static void add(JPanel column, Component child) {
        if (child instanceof JComponent component) {
            component.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        column.add(child);
    }

    static void space(JPanel column, int height) {
        column.add(Box.createVerticalStrut(height));
    }

    static JTextArea text(String message) {
        JTextArea text = new JTextArea(message) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        text.setForeground(MUTED);
        text.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setEditable(false);
        text.setFocusable(false);
        text.setOpaque(false);
        return text;
    }

    static JButton button(String text, int mnemonic, boolean primary) {
        var button = new JButton(text) {
            @Override
            public Color getForeground() {
                return isEnabled() ? (primary ? WHITE : INK) : DISABLED;
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                var g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    var model = getModel();
                    Color fill = !isEnabled() ? CANVAS : primary
                            ? (model.isPressed() || model.isRollover() ? BLUE.darker() : BLUE)
                            : (model.isPressed() || model.isRollover() ? SOFT_BLUE : WHITE);
                    g.setColor(fill);
                    g.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 10, 10);
                    g.setColor(hasFocus() ? FOCUS : primary && isEnabled() ? fill : RULE);
                    g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 10, 10);
                    if (hasFocus() && primary) {
                        g.setColor(WHITE);
                        g.drawRoundRect(3, 3, getWidth() - 7, getHeight() - 7, 8, 8);
                    }
                } finally {
                    g.dispose();
                }
                super.paintComponent(graphics);
            }
        };
        button.setUI(new BasicButtonUI() {
            @Override
            protected void paintText(Graphics graphics, AbstractButton control, Rectangle bounds, String caption) {
                graphics.setColor(control.getForeground());
                BasicGraphicsUtils.drawStringUnderlineCharAt(graphics, caption, control.getDisplayedMnemonicIndex(),
                        bounds.x, bounds.y + graphics.getFontMetrics().getAscent());
            }
        });
        button.setMnemonic(mnemonic);
        button.setFont(new Font("Segoe UI", Font.BOLD, 13));
        button.setBorder(new EmptyBorder(6, 12, 6, 12));
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        return button;
    }

    static <T> JComboBox<T> combo(T[] values) {
        var combo = new JComboBox<>(values);
        combo.setBackground(WHITE);
        combo.setForeground(INK);
        combo.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        combo.setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                var arrow = new BasicArrowButton(SwingConstants.SOUTH, SOFT_BLUE, RULE, INK, WHITE);
                arrow.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, RULE));
                arrow.setFocusable(false);
                arrow.setPreferredSize(new Dimension(24, 27));
                return arrow;
            }

            @Override
            public void paintCurrentValueBackground(Graphics graphics, Rectangle bounds, boolean hasFocus) {
                graphics.setColor(!combo.isEnabled() ? CANVAS : hasFocus ? SOFT_BLUE : WHITE);
                graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }

            @Override
            public void paintCurrentValue(Graphics graphics, Rectangle bounds, boolean hasFocus) {
                super.paintCurrentValue(graphics, bounds, hasFocus);
                if (hasFocus && combo.isEnabled()) {
                    graphics.setColor(FOCUS);
                    graphics.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
                }
            }
        });
        combo.setBorder(BorderFactory.createLineBorder(RULE));
        combo.setRenderer((list, value, index, selected, focused) -> {
            var item = label(value == null ? "" : value.toString(), 13, Font.PLAIN,
                    list.isEnabled() ? INK : DISABLED);
            item.setBorder(new EmptyBorder(4, 8, 4, 8));
            item.setOpaque(true);
            item.setBackground(selected ? SOFT_BLUE : WHITE);
            return item;
        });
        return combo;
    }

    static JScrollPane table(String name, String[] columns, List<String[]> rows, int maxRows) {
        var data = new DefaultTableModel(rows.toArray(String[][]::new), columns) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        var table = new JTable(data);
        table.getAccessibleContext().setAccessibleName(name);
        table.setRowHeight(24);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(false);
        table.setGridColor(RULE);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.getTableHeader().setReorderingAllowed(false);
        var header = table.getTableHeader();
        header.setPreferredSize(new Dimension(0, 27));
        var numericColumns = new boolean[columns.length];
        for (int index = 0; index < columns.length; index++) {
            int column = index;
            numericColumns[index] = rows.stream().anyMatch(row -> numeric(row[column]))
                    && rows.stream().allMatch(row -> numeric(row[column]) || "—".equals(row[column]));
        }
        header.setDefaultRenderer((grid, value, selected, focus, row, column) -> {
            var cell = label(value.toString(), 12, Font.BOLD, INK);
            cell.setOpaque(true);
            cell.setBackground(SOFT_BLUE);
            cell.setBorder(new EmptyBorder(0, 8, 0, 8));
            if (numericColumns[grid.convertColumnIndexToModel(column)]) {
                cell.setHorizontalAlignment(SwingConstants.RIGHT);
            }
            return cell;
        });
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable grid, Object value, boolean selected,
                                                            boolean focus, int row, int column) {
                super.getTableCellRendererComponent(grid, value, selected, focus, row, column);
                setBackground(selected ? SOFT_BLUE : row % 2 == 0 ? WHITE : STRIPE);
                setForeground(INK);
                setBorder(focus ? BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(FOCUS),
                        new EmptyBorder(0, 7, 0, 7)) : new EmptyBorder(0, 8, 0, 8));
                String shown = value == null ? "" : value.toString();
                setHorizontalAlignment(numeric(shown) || numericColumns[grid.convertColumnIndexToModel(column)] ? RIGHT : LEFT);
                setToolTipText(shown.isBlank() ? null : shown);
                return this;
            }
        });
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        if (columns.length == 2) {
            table.getColumnModel().getColumn(0).setPreferredWidth(170);
            table.getColumnModel().getColumn(1).setPreferredWidth(470);
        }
        int height = Math.min(maxRows, rows.size()) * table.getRowHeight() + 29;
        var scroll = new JScrollPane(table, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(RULE));
        scroll.setPreferredSize(new Dimension(400, height));
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        return scroll;
    }

    static JPanel pair() {
        var panel = new JPanel(new GridLayout(1, 0, 14, 0));
        panel.setOpaque(false);
        return panel;
    }

    private static boolean numeric(String shown) {
        return shown.matches("[0-9]+(?:,[0-9]+)?(?: (?:ms|s))?");
    }

    static JComponent image(String description, BufferedImage source) {
        var component = new JLabel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    double scale = Math.min((getWidth() - 16d) / source.getWidth(), (getHeight() - 16d) / source.getHeight());
                    if (scale > 0) {
                        int width = (int) (source.getWidth() * scale);
                        int height = (int) (source.getHeight() * scale);
                        g.drawImage(source, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, null);
                    }
                } finally {
                    g.dispose();
                }
            }
        };
        component.setPreferredSize(new Dimension(240, 197));
        component.setMinimumSize(new Dimension(130, 162));
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, 208));
        component.setName("sample-image");
        component.setOpaque(true);
        component.setBackground(CANVAS);
        component.getAccessibleContext().setAccessibleName(description);
        return component;
    }

    private static final class ViewColumn extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle rect, int direction, int orientation) { return 20; }
        @Override public int getScrollableBlockIncrement(Rectangle rect, int direction, int orientation) {
            return Math.max(20, rect.height - 20);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
