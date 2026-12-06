package ems.ui;

import ems.auth.SignInService.Session;
import ems.employee.EmployeeProfileService;
import ems.employee.EmployeeProfileService.Match;
import ems.employee.EmployeeProfileService.Profile;
import ems.employee.NewHireService;
import ems.payroll.PayHistoryService;
import ems.payroll.PayHistoryService.PayStatement;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import javax.swing.*;
import static ems.ui.Pages.*;

final class EmployeePages {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US);
    private static final String[] PAY_LABELS = {"Gross pay", "Federal tax", "Medicare", "Social Security",
            "State tax", "401(k)", "Health care", "Net pay"};
    private final SignInWindow app;
    private final Session session;
    private final EmployeeProfileService profiles = new EmployeeProfileService();

    EmployeePages(SignInWindow app, Session session) {
        this.app = app;
        this.session = session;
    }

    void profile() {
        JPanel body = vertical();
        JTextField id = new JTextField(Integer.toString(session.employeeId()), 12);
        JButton view = button("View Profile", true);
        JPanel lookup = card(new BorderLayout(10, 0));
        lookup.add(field("Employee ID", id), BorderLayout.CENTER);
        lookup.add(view, BorderLayout.EAST);
        lookup.setMaximumSize(new Dimension(Integer.MAX_VALUE, 83));
        add(body, lookup);
        body.add(Box.createVerticalStrut(12));
        JPanel details = vertical();
        add(body, details);
        add(details, muted("Enter your employee ID to view your profile."));
        view.addActionListener(event -> {
            details.removeAll();
            details.revalidate();
            details.repaint();
            try {
                int requested = Integer.parseInt(id.getText().strip());
                if (requested <= 0) throw new NumberFormatException();
                work(view, () -> profiles.findOwnProfile(session, requested), profile -> {
                    if (profile.isPresent()) add(details, profileCards(profile.get(), null, null));
                    else add(details, muted("ID not found."));
                    details.revalidate();
                    details.repaint();
                });
            } catch (NumberFormatException error) {
                error(view, "Enter a valid employee ID.");
            }
        });
        id.addActionListener(event -> view.doClick());
        app.page("My Profile", "Back to Dashboard", this::dashboard, scroll(body));
    }

    void employeeRecord(Match match, Runnable back, Runnable edit) {
        JPanel body = vertical();
        JLabel status = muted("Loading employee record…");
        add(body, status);
        app.page("Employee Record", "Back to Results", back, scroll(body));
        work(status, () -> profiles.findForHr(session, match.employeeId()), result -> {
            body.removeAll();
            if (result.isPresent()) add(body, profileCards(result.get(), match, edit));
            else add(body, muted("Employee record not found."));
            body.revalidate();
            body.repaint();
        }, () -> {
            if (status.isShowing()) status.setText("Employee record unavailable.");
        });
    }

    private static JPanel profileCards(Profile profile, Match match, Runnable edit) {
        JPanel content = vertical();
        JPanel identity = card(new BorderLayout(12, 4));
        String initials = profile.firstName().strip().isEmpty() ? "" : profile.firstName().strip().substring(0, 1);
        if (!profile.lastName().strip().isEmpty()) initials += profile.lastName().strip().substring(0, 1);
        JLabel avatar = text(initials.toUpperCase(Locale.ROOT), 25, true);
        avatar.setForeground(EmsTheme.ACCENT);
        identity.add(avatar, BorderLayout.WEST);
        JPanel heading = vertical();
        add(heading, text(profile.firstName() + " " + profile.lastName(), 22, true));
        add(heading, muted("Employee ID " + profile.employeeId()));
        identity.add(heading, BorderLayout.CENTER);
        if (edit != null) {
            JButton button = button("Edit Employee", true);
            button.addActionListener(event -> edit.run());
            identity.add(button, BorderLayout.EAST);
        }
        add(content, identity);
        content.add(Box.createVerticalStrut(12));
        JPanel cards = new JPanel(new GridLayout(2, 2, 12, 12));
        cards.setOpaque(false);
        cards.add(match == null
                ? detailCard("Employment", "Hire date", formatDate(profile.hireDate()))
                : detailCard("Employment", "Job title", value(match.jobTitle()), "Division", value(match.division()),
                        "Hire date", formatDate(profile.hireDate())));
        cards.add(detailCard("Contact", "Email", value(profile.email()), "Phone", value(profile.phone())));
        String locality = join(", ", profile.city(), join(" ", profile.state(), profile.zip()));
        cards.add(detailCard("Personal details", "Date of birth", formatDate(profile.dateOfBirth()),
                "Address", value(join(", ", profile.street(), locality))));
        cards.add(detailCard("Emergency contact", "Name", value(profile.emergencyName()),
                "Phone", value(profile.emergencyPhone())));
        add(content, cards);
        return content;
    }

    private static JPanel detailCard(String title, String... fields) {
        JPanel pane = card(new BorderLayout(0, 9));
        pane.add(text(title, 17, true), BorderLayout.NORTH);
        JPanel lines = vertical();
        for (int i = 0; i < fields.length; i += 2) {
            add(lines, muted(fields[i]));
            JTextArea data = new JTextArea(fields[i + 1]);
            data.setEditable(false);
            data.setFocusable(false);
            data.setOpaque(false);
            data.setForeground(EmsTheme.TEXT);
            data.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            data.setLineWrap(true);
            data.setWrapStyleWord(true);
            add(lines, data);
            lines.add(Box.createVerticalStrut(5));
        }
        pane.add(lines, BorderLayout.CENTER);
        return pane;
    }

    void newHires() {
        NewHireService service = new NewHireService();
        JTable table = table("Employee ID", "First name", "Last name", "Hire date");
        JLabel range = muted("Loading hire dates…");
        JLabel count = muted(" ");
        JPanel results = resultCard("Hiring results", range, count, table);
        int[] searchVersion = {0};
        DateRange filters = new DateRange("hire", true, (a, b) -> {
            int version = ++searchVersion[0];
            work(table, () -> service.find(session, a, b), hires -> {
                    if (version != searchVersion[0]) return;
                    rows(table, hires.stream().map(row -> new Object[]{row.employeeId(), row.firstName(),
                            row.lastName(), formatDate(row.hireDate())}).toList());
                    range.setText(formatDate(a) + " through " + formatDate(b));
                    count.setText(hires.isEmpty() ? "No hires in this range" : employees(hires.size()));
            });
        });
        JPanel filterCard = card(new BorderLayout());
        filterCard.add(filters);
        JPanel page = new JPanel(new BorderLayout(0, 12));
        page.setOpaque(false);
        page.add(filterCard, BorderLayout.NORTH);
        page.add(results, BorderLayout.CENTER);
        app.page("New Hires", "Back to Dashboard", this::dashboard, page);
        work(range, () -> service.availableDates(session), dates -> {
            filters.availability("hire", dates.first(), dates.last());
            if (dates.first() != null) filters.apply.doClick();
            else range.setText("No hire dates available.");
        }, () -> {
            if (range.getText().equals("Loading hire dates…") && !filters.apply.isEnabled()) {
                range.setText("Hire dates unavailable.");
            }
        });
    }

    void payHistory(Match subject) {
        payHistory(subject, this::dashboard);
    }

    void payHistory(Match subject, Runnable back) {
        JTable table = table("Pay date", "Gross pay", "Net pay");
        alignRight(table, 1, 2);
        JLabel selectedDate = muted("Select a pay statement.");
        JLabel[] amounts = Arrays.stream(PAY_LABELS).map(label -> text("—", 13, false)).toArray(JLabel[]::new);
        JButton download = button("Download PDF", false);
        download.setEnabled(false);
        JPanel detail = card(new BorderLayout(0, 12));
        JPanel detailHeader = vertical();
        add(detailHeader, text("Statement details", 19, true));
        add(detailHeader, selectedDate);
        detail.add(detailHeader, BorderLayout.NORTH);
        JPanel items = vertical();
        for (int i = 0; i < PAY_LABELS.length; i++) {
            if (i == 1 || i == PAY_LABELS.length - 1) {
                items.add(Box.createVerticalStrut(6));
                add(items, i == 1 ? muted("Deductions") : new JSeparator());
            }
            JPanel item = new JPanel(new BorderLayout(8, 0));
            item.setOpaque(false);
            boolean net = i == PAY_LABELS.length - 1;
            JLabel label = text(PAY_LABELS[i], net ? 16 : 13, net);
            if (net) {
                label.setForeground(EmsTheme.ACCENT);
                amounts[i].setForeground(EmsTheme.ACCENT);
                amounts[i].setFont(label.getFont());
            }
            item.add(label, BorderLayout.WEST);
            item.add(amounts[i], BorderLayout.EAST);
            add(items, item);
            items.add(Box.createVerticalStrut(5));
        }
        detail.add(items, BorderLayout.CENTER);
        detail.add(download, BorderLayout.SOUTH);

        class Statements {
            List<PayStatement> all = List.of();
            List<PayStatement> visible = List.of();
            PayStatement selected() {
                int index = table.getSelectedRow();
                return index >= 0 && index < visible.size() ? visible.get(index) : null;
            }
            void show(LocalDate a, LocalDate b) {
                visible = all.stream().filter(row -> (a == null && b == null) || (row.date() != null
                        && (a == null || !row.date().isBefore(a))
                        && (b == null || !row.date().isAfter(b)))).toList();
                rows(table, visible.stream().map(row -> new Object[]{formatDate(row.date()), money(row.earnings()), money(net(row))}).toList());
                if (!visible.isEmpty()) table.setRowSelectionInterval(0, 0);
                else refresh();
            }
            void refresh() {
                PayStatement row = selected();
                selectedDate.setText(row == null ? "No statements in this range." : formatDate(row.date()));
                BigDecimal[] values = row == null ? new BigDecimal[PAY_LABELS.length] : amounts(row);
                for (int i = 0; i < values.length; i++) amounts[i].setText(money(values[i]));
                download.setEnabled(row != null);
            }
        }
        Statements statements = new Statements();
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) statements.refresh();
        });
        DateRange filters = new DateRange("pay", false, statements::show);
        JPanel left = card(new BorderLayout(0, 9));
        JPanel top = vertical();
        add(top, text("Pay statements", 19, true));
        add(top, muted(subject == null ? "Most recent first" : subject.fullName() + " · Employee ID " + subject.employeeId()));
        top.add(Box.createVerticalStrut(8));
        add(top, filters);
        left.add(top, BorderLayout.NORTH);
        left.add(scroll(table), BorderLayout.CENTER);

        int employeeId = subject == null ? session.employeeId() : subject.employeeId();
        download.addActionListener(event -> {
            PayStatement row = statements.selected();
            if (row == null) return;
            var path = Exports.choose(download, "pay-statement-" + employeeId + "-" + row.date() + ".pdf");
            if (path == null) return;
            var lines = new java.util.ArrayList<>(List.of("Demo pay statement", "Employee ID " + employeeId,
                    "Pay date: " + formatDate(row.date())));
            BigDecimal[] values = amounts(row);
            for (int i = 0; i < values.length; i++) lines.add(PAY_LABELS[i] + ": " + money(values[i]));
            work(download, () -> {
                Exports.payPdf(path, lines);
                return path;
            }, saved -> JOptionPane.showMessageDialog(app.frame(), "Saved " + saved.getFileName(),
                    "Pay Statement", JOptionPane.INFORMATION_MESSAGE), statements::refresh);
        });

        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints position = new GridBagConstraints();
        position.fill = GridBagConstraints.BOTH;
        position.weightx = .57;
        position.weighty = 1;
        position.insets = new Insets(0, 0, 0, 12);
        split.add(left, position);
        position.gridx = 1;
        position.weightx = .43;
        position.insets = new Insets(0, 0, 0, 0);
        split.add(detail, position);
        app.page(subject == null ? "My Pay History" : "Employee Pay History",
                subject == null ? "Back to Dashboard" : "Back to Results", back, split);
        PayHistoryService service = new PayHistoryService();
        selectedDate.setText("Loading pay statements…");
        work(selectedDate, () -> subject == null ? service.findOwnStatements(session)
                : service.findForHr(session, employeeId), list -> {
            statements.all = list;
            var dates = list.stream().map(PayStatement::date).filter(java.util.Objects::nonNull).sorted().toList();
            filters.availability("pay", dates.isEmpty() ? null : dates.getFirst(), dates.isEmpty() ? null : dates.getLast());
            statements.show(null, null);
        }, () -> {
            if (selectedDate.getText().equals("Loading pay statements…")) selectedDate.setText("Pay statements unavailable.");
        });
    }

    static JPanel resultCard(String title, JLabel subtitle, JComponent action, JTable table) {
        JPanel results = card(new BorderLayout(0, 10));
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JPanel heading = vertical();
        add(heading, text(title, 19, true));
        add(heading, subtitle);
        header.add(heading, BorderLayout.CENTER);
        header.add(action, BorderLayout.EAST);
        results.add(header, BorderLayout.NORTH);
        results.add(scroll(table), BorderLayout.CENTER);
        return results;
    }

    static String employees(int count) { return count + (count == 1 ? " employee" : " employees"); }
    static String formatDate(LocalDate date) { return date == null ? "—" : date.format(DATE); }

    private static BigDecimal number(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }
    private static BigDecimal net(PayStatement row) {
        return number(row.earnings()).subtract(number(row.federalTax())).subtract(number(row.medicare()))
                .subtract(number(row.socialSecurity())).subtract(number(row.stateTax()))
                .subtract(number(row.retirement())).subtract(number(row.healthCare()));
    }

    private static BigDecimal[] amounts(PayStatement row) {
        return new BigDecimal[]{row.earnings(), row.federalTax(), row.medicare(), row.socialSecurity(),
            row.stateTax(), row.retirement(), row.healthCare(), net(row)};
    }

    private static String join(String separator, String... values) {
        return Arrays.stream(values).filter(value -> value != null && !value.isBlank()).collect(Collectors.joining(separator));
    }

    private void dashboard() { app.dashboard(session); }
}
