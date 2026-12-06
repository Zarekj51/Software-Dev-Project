package ems.ui;

import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import ems.employee.AddEmployeeService;
import ems.employee.EmployeeProfileService;
import ems.employee.EmployeeProfileService.Match;
import ems.employee.EmployeeProfileService.SearchField;
import ems.employee.SalaryService;
import ems.employee.SalaryService.SalaryChange;
import ems.payroll.HrReportService;
import ems.payroll.HrReportService.Group;
import java.awt.*;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import static ems.ui.Pages.*;

final class HrPages {
    private static final String[] DIRECTORY = {"Employee ID", "Full name", "Job title", "Division", "Work email"};
    private static final String[] SALARY = {"Employee ID", "Name", "Previous salary", "New salary", "Increase amount"};
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.US);
    private final SignInWindow app;
    private final Session session;

    HrPages(SignInWindow app, Session session) {
        this.app = app;
        this.session = session;
    }

    void search(boolean hr) {
        JPanel page = new JPanel(new BorderLayout(0, 12));
        page.setOpaque(false);
        JComboBox<SearchField> mode = new JComboBox<>(SearchField.values());
        mode.setSelectedItem(SearchField.NAME);
        JTextField input = new JTextField(18);
        JPasswordField ssn = new JPasswordField(18);
        JPanel inputs = new JPanel(new CardLayout());
        inputs.add(input, "text");
        inputs.add(ssn, "ssn");
        JLabel prompt = muted("Name");
        prompt.setLabelFor(input);
        mode.addActionListener(event -> {
            boolean sensitive = mode.getSelectedItem() == SearchField.SSN;
            prompt.setText(mode.getSelectedItem().toString());
            prompt.setLabelFor(sensitive ? ssn : input);
            ((CardLayout) inputs.getLayout()).show(inputs, sensitive ? "ssn" : "text");
            input.setText("");
            ssn.setText("");
        });
        JButton search = button("Search", true);
        JPanel filters = card(new BorderLayout(10, 6));
        filters.add(field("Search by", mode), BorderLayout.WEST);
        JPanel query = new JPanel(new BorderLayout(0, 5));
        query.setOpaque(false);
        query.add(prompt, BorderLayout.NORTH);
        query.add(inputs, BorderLayout.CENTER);
        filters.add(query, BorderLayout.CENTER);
        filters.add(search, BorderLayout.EAST);
        filters.add(muted("Results show basic work information."), BorderLayout.SOUTH);
        page.add(filters, BorderLayout.NORTH);

        JTable table = table(DIRECTORY);
        table.getColumnModel().getColumn(0).setPreferredWidth(85);
        table.getColumnModel().getColumn(4).setPreferredWidth(240);
        JLabel state = muted("Enter a search value.");
        JPanel results = EmployeePages.resultCard("Search results", state, muted(""), table);
        JPanel split = new JPanel(new BorderLayout(12, 0));
        split.setOpaque(false);
        split.add(results, BorderLayout.CENTER);

        EmployeeProfileService profiles = new EmployeeProfileService();
        EmployeePages employeePages = new EmployeePages(app, session);
        AddEmployeeService management = new AddEmployeeService();

        class SearchState {
            List<Match> matches = List.of();
            void show(List<Match> newMatches, Integer selected) {
                matches = newMatches;
                rows(table, matches.stream().map(match -> new Object[]{match.employeeId(), match.fullName(),
                        value(match.jobTitle()), value(match.division()), value(match.workEmail())}).toList());
                state.setText(matches.isEmpty() ? "No matching employees." : EmployeePages.employees(matches.size()));
                if (selected != null) {
                    for (int i = 0; i < matches.size(); i++) {
                        if (matches.get(i).employeeId() == selected) table.setRowSelectionInterval(i, i);
                    }
                }
            }
            Match selected() {
                int index = table.getSelectedRow();
                return index >= 0 && index < matches.size() ? matches.get(index) : null;
            }
        }
        SearchState current = new SearchState();
        search.addActionListener(event -> {
            SearchField field = (SearchField) mode.getSelectedItem();
            char[] secret = field == SearchField.SSN ? ssn.getPassword() : null;
            String term;
            try { term = secret == null ? input.getText().strip() : new String(secret).strip(); }
            finally {
                if (secret != null) {
                    Arrays.fill(secret, '\0');
                    ssn.setText("");
                }
            }
            if (term.isBlank()) {
                error(search, "Enter a search value.");
                return;
            }
            work(search, () -> hr ? profiles.searchForHr(session, field, term)
                    : profiles.searchDirectory(session, field, term), matches -> current.show(matches, null));
        });
        input.addActionListener(event -> search.doClick());
        ssn.addActionListener(event -> search.doClick());

        if (hr) {
            JLabel name = text("Select an employee", 17, true);
            JLabel detail = muted(" ");
            JLabel account = muted(" ");
            JButton view = button("View Record", true);
            JButton edit = button("Edit Employee", false);
            JButton pay = button("View Pay History", false);
            JButton invitation = button("Issue Activation Code", false);
            JButton delete = button("Delete Employee", false);
            delete.setForeground(new Color(0xFF8790));
            JPanel actions = vertical();
            add(actions, text("Employee record", 19, true));
            actions.add(Box.createVerticalStrut(12));
            add(actions, name);
            add(actions, detail);
            actions.add(Box.createVerticalStrut(10));
            for (JButton action : new JButton[]{view, edit, pay, invitation, delete}) {
                if (action == delete) {
                    add(actions, account);
                    actions.add(Box.createVerticalStrut(8));
                    add(actions, new JSeparator());
                    actions.add(Box.createVerticalStrut(8));
                }
                action.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
                action.setEnabled(false);
                add(actions, action);
                actions.add(Box.createVerticalStrut(6));
            }
            JPanel record = card(new BorderLayout());
            record.setPreferredSize(new Dimension(226, 0));
            record.add(actions, BorderLayout.NORTH);
            split.add(record, BorderLayout.EAST);

            Runnable refreshSelection = () -> {
                Match selected = current.selected();
                boolean present = selected != null;
                for (JButton action : new JButton[]{view, edit, pay, delete}) action.setEnabled(present);
                invitation.setEnabled(false);
                name.setText(present ? selected.fullName() : "Select an employee");
                detail.setText(present ? "Employee ID " + selected.employeeId() : " ");
                account.setText(present ? "Checking account…" : " ");
                if (present) work(account, () -> management.hasAccount(session, selected.employeeId()), exists -> {
                    if (!selected.equals(current.selected())) return;
                    invitation.setEnabled(!exists);
                    account.setText(exists ? "Account already active" : "No sign-in account");
                });
            };
            table.getSelectionModel().addListSelectionListener(event -> {
                if (!event.getValueIsAdjusting()) refreshSelection.run();
            });

            java.util.function.Consumer<Match> reload = selected -> {
                work(table, () -> profiles.searchForHr(session, SearchField.ID, Integer.toString(selected.employeeId())),
                        match -> {
                            List<Match> refreshed = new java.util.ArrayList<>(current.matches);
                            int index = refreshed.indexOf(selected);
                            if (index >= 0 && !match.isEmpty()) refreshed.set(index, match.getFirst());
                            current.show(refreshed, selected.employeeId());
                        });
            };
            edit.addActionListener(event -> {
                Match selected = current.selected();
                if (selected == null) return;
                Runnable back = app.returnToPage();
                edit(selected.employeeId(), back, () -> { back.run(); reload.accept(selected); });
            });
            view.addActionListener(event -> {
                Match selected = current.selected();
                if (selected == null) return;
                Runnable back = app.returnToPage();
                openRecord(employeePages, selected, back, () -> {
                    back.run();
                    reload.accept(selected);
                });
            });
            pay.addActionListener(event -> {
                Match selected = current.selected();
                if (selected != null) employeePages.payHistory(selected, app.returnToPage());
            });
            invitation.addActionListener(event -> {
                Match selected = current.selected();
                if (selected == null) return;
                work(invitation, () -> management.issueActivation(session, selected.employeeId()), generated ->
                        JOptionPane.showMessageDialog(app.frame(), new ActivateAccountDialog.InvitationPanel(generated),
                                "Employee Activation", JOptionPane.INFORMATION_MESSAGE), refreshSelection);
            });
            delete.addActionListener(event -> {
                Match selected = current.selected();
                if (selected == null || !confirmDelete(selected)) return;
                work(delete, () -> {
                    management.delete(session, selected.employeeId());
                    return selected;
                }, removed -> {
                    current.show(current.matches.stream().filter(match -> match.employeeId() != removed.employeeId()).toList(), null);
                    state.setText("Deleted " + removed.fullName() + " (employee ID " + removed.employeeId() + ").");
                });
            });
        }
        page.add(split, BorderLayout.CENTER);
        app.page(hr ? "Find Employees" : "Employee Directory", "Back to Dashboard", this::dashboard, page);
    }

    private void openRecord(EmployeePages employeePages, Match employee, Runnable back, Runnable saved) {
        employeePages.employeeRecord(employee, back, () -> edit(employee.employeeId(),
                () -> openRecord(employeePages, employee, back, saved), saved));
    }

    private boolean confirmDelete(Match match) {
        JDialog dialog = new JDialog(app.frame(), "Delete employee?", true);
        JPanel content = card(new BorderLayout(0, 12));
        JPanel message = vertical();
        add(message, text("Delete employee?", 22, true));
        message.add(Box.createVerticalStrut(8));
        add(message, text(match.fullName(), 16, true));
        add(message, muted("Employee ID " + match.employeeId()));
        message.add(Box.createVerticalStrut(8));
        add(message, muted("This permanently deletes the record, sign-in account, and pay history."));
        content.add(message, BorderLayout.CENTER);
        JButton cancel = button("Cancel", false);
        JButton delete = button("Delete Employee", false);
        delete.setForeground(new Color(0xFF8790));
        boolean[] confirmed = {false};
        cancel.addActionListener(event -> dialog.dispose());
        delete.addActionListener(event -> { confirmed[0] = true; dialog.dispose(); });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(delete);
        content.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(cancel);
        dialog.getRootPane().registerKeyboardAction(event -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.pack();
        dialog.setLocationRelativeTo(app.frame());
        SwingUtilities.invokeLater(cancel::requestFocusInWindow);
        dialog.setVisible(true);
        return confirmed[0];
    }

    void edit(Integer id, Runnable back) { edit(id, back, back); }

    private void edit(Integer id, Runnable back, Runnable saved) {
        new EmployeeForm(app, session, id, back, saved).open();
    }

    private record Increase(BigDecimal min, BigDecimal max, BigDecimal percentage) {
        String range() { return money(min) + " – " + money(max); }
        String rate() { return percentage.stripTrailingZeros().toPlainString() + "%"; }
    }

    void salary() {
        SalaryService service = new SalaryService();
        JTextField min = new JTextField(15);
        JTextField max = new JTextField(15);
        JTextField percentage = new JTextField(15);
        JButton preview = button("Preview Increase", false);
        JButton apply = button("Apply Increase", true);
        apply.setEnabled(false);
        JLabel count = text("—", 39, true);
        count.setForeground(EmsTheme.ACCENT);
        JLabel details = muted("Enter a salary range and preview the increase.");
        JButton affected = button("View affected employees", false);
        affected.setEnabled(false);
        JPanel form = card(new BorderLayout());
        JPanel fields = vertical();
        add(fields, text("Increase settings", 20, true));
        fields.add(Box.createVerticalStrut(12));
        add(fields, field("Minimum salary ($)", min));
        fields.add(Box.createVerticalStrut(10));
        add(fields, field("Maximum salary ($)", max));
        fields.add(Box.createVerticalStrut(10));
        add(fields, field("Increase (%)", percentage));
        fields.add(Box.createVerticalStrut(10));
        add(fields, muted("Both salary limits are included."));
        form.add(fields, BorderLayout.NORTH);
        form.add(preview, BorderLayout.SOUTH);
        JPanel result = card(new BorderLayout(0, 12));
        JPanel summary = vertical();
        add(summary, text("Increase preview", 20, true));
        summary.add(Box.createVerticalStrut(18));
        add(summary, count);
        add(summary, muted("Matching employees"));
        summary.add(Box.createVerticalStrut(12));
        add(summary, details);
        summary.add(Box.createVerticalStrut(12));
        add(summary, affected);
        result.add(summary, BorderLayout.CENTER);
        result.add(apply, BorderLayout.SOUTH);

        class PreviewState {
            Increase input;
            List<SalaryChange> rows = List.of();
            int generation;
            void clear() {
                ++generation;
                input = null;
                rows = List.of();
                count.setText("—");
                details.setText("Preview the entered salary range.");
                apply.setEnabled(false);
                affected.setEnabled(false);
            }
        }
        PreviewState current = new PreviewState();
        DocumentListener changed = new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { current.clear(); }
            public void removeUpdate(DocumentEvent event) { current.clear(); }
            public void changedUpdate(DocumentEvent event) { current.clear(); }
        };
        for (JTextField field : new JTextField[]{min, max, percentage}) field.getDocument().addDocumentListener(changed);
        preview.addActionListener(event -> {
            current.clear();
            int generation = current.generation;
            try {
                Increase input = new Increase(number(min.getText()), number(max.getText()), number(percentage.getText()));
                work(preview, () -> service.preview(session, input.min, input.max, input.percentage), matches -> {
                    if (generation != current.generation) return;
                    current.input = input;
                    current.rows = matches;
                    count.setText(Integer.toString(matches.size()));
                    details.setText(matches.isEmpty() ? "No employees match this range." : input.range() + "  ·  " + input.rate());
                    apply.setEnabled(!matches.isEmpty());
                    affected.setEnabled(!matches.isEmpty());
                });
            } catch (IllegalArgumentException error) {
                error(preview, error.getMessage());
            }
        });
        affected.addActionListener(event -> {
            JTable table = table("Employee ID", "Name", "Current salary", "Projected salary", "Increase amount");
            alignRight(table, 2, 3, 4);
            rows(table, changes(current.rows, true));
            table.setPreferredScrollableViewportSize(new Dimension(650, 230));
            JOptionPane.showMessageDialog(app.frame(), scroll(table), "Affected employees", JOptionPane.PLAIN_MESSAGE);
        });
        apply.addActionListener(event -> {
            Increase input = current.input;
            if (input == null || current.rows.isEmpty()) return;
            Object[] buttons = {"Apply Increase", "Cancel"};
            int answer = JOptionPane.showOptionDialog(app.frame(),
                    "Apply a " + input.rate() + " increase to " + EmployeePages.employees(current.rows.size())
                            + " earning " + input.range() + "?",
                    "Confirm Salary Increase", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE,
                    null, buttons, buttons[1]);
            if (answer != JOptionPane.OK_OPTION) return;
            List<SalaryChange> matches = current.rows;
            current.clear();
            for (JComponent control : new JComponent[]{min, max, percentage, preview}) control.setEnabled(false);
            work(apply, () -> service.applyPreview(session, input.min, input.max, input.percentage, matches),
                    updates -> salaryResults(input, updates), () -> {
                        current.clear();
                        for (JComponent control : new JComponent[]{min, max, percentage, preview}) control.setEnabled(true);
                    });
        });

        JPanel page = new JPanel(new GridLayout(1, 2, 12, 0));
        page.setOpaque(false);
        page.add(form);
        page.add(result);
        app.page("Salary Increase", "Back to Dashboard", this::dashboard, page);
    }

    private void salaryResults(Increase increase, List<SalaryChange> updates) {
        JPanel page = new JPanel(new BorderLayout(0, 12));
        JPanel banner = card(new BorderLayout(0, 5));
        banner.add(text("Increase applied", 21, true), BorderLayout.NORTH);
        banner.add(muted(EmployeePages.employees(updates.size()) + " updated  ·  "
                + increase.range() + "  ·  " + increase.rate()), BorderLayout.CENTER);
        page.add(banner, BorderLayout.NORTH);
        JTable table = table(SALARY);
        alignRight(table, 2, 3, 4);
        rows(table, changes(updates, true));
        JButton download = button("Download Results (CSV)", false);
        download.addActionListener(event -> export(download, "salary-increase-results.csv", SALARY, changes(updates, false)));
        page.add(EmployeePages.resultCard("Increase results", muted("Previous and new salaries"), download, table), BorderLayout.CENTER);
        app.page("Salary Increase", "Back to Dashboard", this::dashboard, page);
    }

    private static List<Object[]> changes(List<SalaryChange> records, boolean display) {
        return records.stream().map(change -> new Object[]{change.employeeId(), change.name(),
                display ? money(change.previousSalary()) : change.previousSalary(),
                display ? money(change.newSalary()) : change.newSalary(),
                display ? money(change.increaseAmount()) : change.increaseAmount()}).toList();
    }

    static BigDecimal number(String input) {
        String value = input.strip();
        if (!value.matches("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]+)?")) {
            throw new IllegalArgumentException("Enter a valid number.");
        }
        return new BigDecimal(value.replace(",", ""));
    }

    private enum ReportType {
        DIVISION("Monthly Pay by Division", Group.DIVISION, "Division"),
        TITLE("Monthly Pay by Job Title", Group.JOB_TITLE, "Job title"),
        STAFF("Employees by Job Title", null, "Job title");

        final String label;
        final Group group;
        final String column;

        ReportType(String label, Group group, String column) {
            this.label = label;
            this.group = group;
            this.column = column;
        }

        @Override public String toString() { return label; }
    }

    private record ReportData(String title, String subtitle, String[] columns, List<Object[]> values, boolean payroll) {}

    void reports() {
        HrReportService service = new HrReportService();
        JComboBox<ReportType> type = new JComboBox<>(ReportType.values());
        JComboBox<YearMonth> month = new JComboBox<>();
        month.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                     boolean selected, boolean focus) {
                return super.getListCellRendererComponent(list, value instanceof YearMonth date ? date.format(MONTH) : value,
                        index, selected, focus);
            }
        });
        JPanel monthField = field("Payroll month", month);
        type.addActionListener(event -> monthField.setVisible(type.getSelectedItem() != ReportType.STAFF));
        JButton run = button("Run Report", true);
        JPanel filters = card(new BorderLayout(12, 0));
        filters.add(field("Report", type), BorderLayout.CENTER);
        JPanel right = new JPanel(new BorderLayout(12, 0));
        right.setOpaque(false);
        right.add(monthField, BorderLayout.CENTER);
        right.add(run, BorderLayout.EAST);
        filters.add(right, BorderLayout.EAST);

        JPanel page = new JPanel(new BorderLayout(0, 12));
        page.add(filters, BorderLayout.NORTH);
        JPanel report = new JPanel(new BorderLayout());
        JLabel empty = muted("Choose a report to run.");
        report.add(empty, BorderLayout.NORTH);
        page.add(report, BorderLayout.CENTER);
        app.page("HR Reports", "Back to Dashboard", this::dashboard, page);
        run.addActionListener(event -> {
            ReportType selected = (ReportType) type.getSelectedItem();
            YearMonth date = (YearMonth) month.getSelectedItem();
            if (selected.group != null && date == null) {
                error(run, "No payroll months are available.");
                return;
            }
            work(run, () -> reportData(service, selected, date), data -> {
                JTable table = table(data.columns);
                if (data.payroll) alignRight(table, 1);
                List<Object[]> displayed = data.payroll ? data.values.stream()
                        .map(row -> new Object[]{row[0], money((BigDecimal) row[1])}).toList() : data.values;
                rows(table, displayed);
                JButton export = button("Download CSV", false);
                export.setEnabled(!data.values.isEmpty());
                export.addActionListener(click -> export(export, "hr-report.csv", data.columns, data.values));
                report.removeAll();
                report.add(EmployeePages.resultCard(data.title, muted(data.values.isEmpty()
                        ? data.subtitle + " · No results" : data.subtitle), export, table));
                report.revalidate();
                report.repaint();
            });
        });
        work(month, () -> service.availableMonths(session), months -> {
            months.forEach(month::addItem);
            if (!months.isEmpty()) run.doClick();
        });
    }

    private ReportData reportData(HrReportService service, ReportType report, YearMonth month) throws java.sql.SQLException {
        if (report.group == null) {
            List<Object[]> employees = service.employeesByTitle(session).stream()
                    .map(row -> new Object[]{row.jobTitle(), row.employeeId(), row.firstName() + " " + row.lastName()}).toList();
            return new ReportData(report.label, EmployeePages.employees(employees.size()),
                    new String[]{"Job title", "Employee ID", "Full name"}, employees, false);
        }
        List<Object[]> totals = new java.util.ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (var row : service.monthlyPay(session, month, report.group)) {
            totals.add(new Object[]{row.group(), row.totalPay()});
            if (row.totalPay() != null) total = total.add(row.totalPay());
        }
        if (!totals.isEmpty()) totals.add(new Object[]{"Total", total});
        return new ReportData(report.label, month.format(MONTH),
                new String[]{report.column, "Total gross pay"}, totals, true);
    }

    private static void export(JButton button, String filename, String[] columns, List<Object[]> rows) {
        var path = Exports.choose(button, filename);
        if (path == null) return;
        work(button, () -> { Exports.csv(path, columns, rows); return path; },
                saved -> JOptionPane.showMessageDialog(button, "Saved " + saved.getFileName() + "."));
    }

    private void dashboard() { app.dashboard(session); }
}
