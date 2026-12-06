package ems.ui;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;

final class Pages {
    private Pages() {}

    static JPanel vertical() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    static void add(JPanel parent, JComponent child) {
        child.setAlignmentX(Component.LEFT_ALIGNMENT);
        parent.add(child);
    }

    static JLabel text(String value, int size, boolean bold) {
        JLabel label = new JLabel(value);
        label.setFont(new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size));
        return label;
    }

    static JLabel muted(String value) {
        JLabel label = text(value, 13, false);
        label.setForeground(EmsTheme.MUTED);
        return label;
    }

    static JPanel card(LayoutManager layout) {
        JPanel panel = new JPanel(layout) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Shape shape = new RoundRectangle2D.Float(.5f, .5f, getWidth()-1, getHeight()-1, 16, 16);
                g.setColor(new Color(0x202F42));
                g.fill(shape);
                g.setColor(new Color(0x516278));
                g.draw(shape);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(16, 18, 16, 18));
        return panel;
    }

    static JButton button(String name, boolean primary) {
        JButton button = new JButton(name) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Shape shape = new RoundRectangle2D.Float(1, 1, getWidth()-2, getHeight()-2, 12, 12);
                if (primary && isEnabled()) {
                    boolean hovered = getModel().isRollover() || getModel().isPressed();
                    g.setPaint(new GradientPaint(0, 0, hovered ? new Color(0x25EBD2) : new Color(0x26C7D2),
                            getWidth(), 0, hovered ? new Color(0x47E6A4) : new Color(0x40D39D)));
                } else {
                    g.setColor(getModel().isRollover() ? new Color(0x31465E) : new Color(0x24374B));
                }
                g.fill(shape);
                g.setColor(isFocusOwner() ? EmsTheme.ACCENT : EmsTheme.OUTLINE);
                g.draw(shape);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(10, 16, 10, 16));
        button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        button.setForeground(primary ? EmsTheme.FIELD : EmsTheme.TEXT);
        return button;
    }

    static JPanel field(String name, JComponent input) {
        JPanel field = new JPanel(new BorderLayout(0, 5));
        field.setOpaque(false);
        JLabel label = muted(name);
        label.setLabelFor(input);
        field.add(label, BorderLayout.NORTH);
        field.add(input, BorderLayout.CENTER);
        return field;
    }

    static JScrollPane scroll(Component content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(EmsTheme.BACKGROUND);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    static JTable table(String... columns) {
        JTable table = new JTable(new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        });
        table.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        table.setRowHeight(36);
        table.setShowVerticalLines(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        return table;
    }

    static void alignRight(JTable table, int... columns) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
        renderer.setHorizontalAlignment(SwingConstants.RIGHT);
        renderer.setBorder(new EmptyBorder(0, 0, 0, 10));
        for (int column : columns) table.getColumnModel().getColumn(column).setCellRenderer(renderer);
    }

    static void rows(JTable table, java.util.List<Object[]> rows) {
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        model.setRowCount(0);
        rows.forEach(model::addRow);
    }

    static String money(BigDecimal value) {
        return value == null ? "—" : NumberFormat.getCurrencyInstance(Locale.US).format(value);
    }

    static String value(Object value) {
        return value == null || value.toString().isBlank() ? "—" : value.toString();
    }

    static <T> void work(JComponent owner, Callable<T> action, Consumer<T> success) {
        work(owner, action, success, () -> {});
    }

    static <T> void work(JComponent owner, Callable<T> action, Consumer<T> success, Runnable settled) {
        owner.setEnabled(false);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return action.call(); }
            @Override protected void done() {
                owner.setEnabled(true);
                if (!owner.isShowing()) return;
                try {
                    success.accept(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException error) {
                    Throwable cause = error.getCause();
                    String message = cause instanceof IllegalArgumentException || cause instanceof IllegalStateException
                            || cause instanceof SecurityException ? cause.getMessage()
                            : "Could not complete the request. Check the database connection and settings.";
                    error(owner, message);
                } finally {
                    settled.run();
                }
            }
        }.execute();
    }

    static void error(Component owner, String message) {
        JOptionPane.showMessageDialog(owner, message, "Employee Management System", JOptionPane.ERROR_MESSAGE);
    }
}
