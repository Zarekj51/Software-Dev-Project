package ems.ui;

import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.function.BiConsumer;
import javax.swing.*;
import static ems.ui.Pages.*;

final class DateRange extends JPanel {
    private static final long serialVersionUID = 1L;
    private final JComboBox<String> preset;
    private final DateField start = new DateField(null);
    private final DateField end = new DateField(null);
    private final JLabel available = muted(" ");
    private LocalDate first;
    private LocalDate last;
    final JButton apply = button("Apply filters", true);

    DateRange(String noun, boolean recentDays, BiConsumer<LocalDate, LocalDate> action) {
        super(new BorderLayout(0, 8));
        setOpaque(false);
        preset = new JComboBox<>(recentDays
                ? new String[]{"All " + noun + " dates", "Last 30 days", "Last 90 days", "This year", "Custom range"}
                : new String[]{"All " + noun + " dates", "This year", "Last year", "Custom range"});
        JPanel fields = new JPanel(new GridLayout(1, 3, 8, 0));
        fields.setOpaque(false);
        fields.add(field("Date range", preset));
        fields.add(field("Start date", start));
        fields.add(field("End date", end));
        add(fields, BorderLayout.NORTH);
        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        footer.add(available, BorderLayout.CENTER);
        footer.add(apply, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        preset.addActionListener(event -> setDates());
        apply.addActionListener(event -> {
            try {
                LocalDate a = start.date();
                LocalDate b = end.date();
                if (a == null || b == null || b.isBefore(a)) {
                    throw new IllegalArgumentException("Choose a start date and an end date on or after it.");
                }
                action.accept(a, b);
            } catch (java.time.format.DateTimeParseException error) {
                error(apply, "Enter dates in YYYY-MM-DD format.");
            } catch (IllegalArgumentException error) {
                error(apply, error.getMessage());
            }
        });
        availability(noun, null, null);
    }

    void availability(String noun, LocalDate first, LocalDate last) {
        this.first = first;
        this.last = last;
        available.setText(first == null ? "No " + noun + " dates available."
                : "Available " + noun + " dates: " + first + " to " + last);
        apply.setEnabled(first != null);
        setDates();
    }

    private void setDates() {
        String selection = (String) preset.getSelectedItem();
        boolean custom = "Custom range".equals(selection);
        start.setEnabled(custom);
        end.setEnabled(custom);
        if (custom) return;
        LocalDate today = LocalDate.now();
        LocalDate a = switch (selection) {
            case "Last 30 days" -> today.minusDays(29);
            case "Last 90 days" -> today.minusDays(89);
            case "This year" -> today.withDayOfYear(1);
            case "Last year" -> today.minusYears(1).withDayOfYear(1);
            default -> first;
        };
        LocalDate b = switch (selection) {
            case "Last 30 days", "Last 90 days", "This year" -> today;
            case "Last year" -> today.withDayOfYear(1).minusDays(1);
            default -> last;
        };
        start.setDate(a);
        end.setDate(b);
    }

    static final class DateField extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JTextField input = new JTextField(9);
        private final JButton calendar = button("▦", false);

        DateField(LocalDate date) {
            super(new BorderLayout(4, 0));
            setOpaque(false);
            input.setDisabledTextColor(EmsTheme.MUTED);
            calendar.setToolTipText("Choose a date");
            calendar.getAccessibleContext().setAccessibleName("Choose a date");
            add(input, BorderLayout.CENTER);
            add(calendar, BorderLayout.EAST);
            calendar.addActionListener(event -> openCalendar());
            setDate(date);
        }

        LocalDate date() {
            return input.getText().isBlank() ? null : LocalDate.parse(input.getText().strip());
        }

        void setDate(LocalDate date) { input.setText(date == null ? "" : date.toString()); }

        @Override public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            input.setEnabled(enabled);
            calendar.setEnabled(enabled);
        }

        private void openCalendar() {
            LocalDate initial;
            try { initial = date(); }
            catch (java.time.format.DateTimeParseException error) { initial = null; }
            YearMonth month = initial == null ? YearMonth.now() : YearMonth.from(initial);
            JPopupMenu popup = new JPopupMenu();
            JPanel panel = new JPanel(new BorderLayout(4, 4));
            popup.add(panel);
            renderMonth(popup, panel, month);
            popup.show(calendar, 0, calendar.getHeight());
        }

        private void renderMonth(JPopupMenu popup, JPanel panel, YearMonth month) {
            panel.removeAll();
            JPanel header = new JPanel(new BorderLayout());
            JButton previous = button("‹", false);
            JButton next = button("›", false);
            JLabel monthLabel = new JLabel(month.format(DateTimeFormatter.ofPattern("MMMM uuuu")), SwingConstants.CENTER);
            previous.addActionListener(event -> renderMonth(popup, panel, month.minusMonths(1)));
            next.addActionListener(event -> renderMonth(popup, panel, month.plusMonths(1)));
            header.add(previous, BorderLayout.WEST);
            header.add(monthLabel, BorderLayout.CENTER);
            header.add(next, BorderLayout.EAST);
            JPanel days = new JPanel(new GridLayout(7, 7, 2, 2));
            for (String day : new String[]{"M", "T", "W", "T", "F", "S", "S"}) {
                days.add(new JLabel(day, SwingConstants.CENTER));
            }
            int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
            for (int cell = 0; cell < 42; cell++) {
                int day = cell - offset + 1;
                if (day < 1 || day > month.lengthOfMonth()) {
                    days.add(new JLabel());
                } else {
                    JButton pick = button(Integer.toString(day), false);
                    pick.setMargin(new Insets(2, 4, 2, 4));
                    pick.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
                    pick.addActionListener(event -> {
                        setDate(month.atDay(day));
                        popup.setVisible(false);
                    });
                    days.add(pick);
                }
            }
            panel.add(header, BorderLayout.NORTH);
            panel.add(days, BorderLayout.CENTER);
            panel.revalidate();
            panel.repaint();
        }
    }
}
