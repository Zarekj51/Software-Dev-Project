package ems.ui;

import ems.auth.SignInService.Session;
import ems.employee.AddEmployeeService;
import ems.employee.AddEmployeeService.Choice;
import ems.employee.AddEmployeeService.Choices;
import ems.employee.AddEmployeeService.NewEmployee;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import javax.swing.*;
import static ems.ui.Pages.*;

final class EmployeeForm {
    private final SignInWindow app;
    private final Session session;
    private final Integer employeeId;
    private final Runnable back;
    private final Runnable saved;
    private final AddEmployeeService service = new AddEmployeeService();

    EmployeeForm(SignInWindow app, Session session, Integer employeeId, Runnable back, Runnable saved) {
        this.app = app;
        this.session = session;
        this.employeeId = employeeId;
        this.back = back;
        this.saved = saved;
    }

    void open() {
        JLabel state = muted("Loading employee form…");
        JPanel body = new JPanel(new BorderLayout());
        body.add(state, BorderLayout.NORTH);
        app.page(title(), backLabel(), back, body);
        work(state, () -> new FormData(service.loadChoices(session),
                employeeId == null ? null : service.loadForEdit(session, employeeId)
                        .orElseThrow(() -> new IllegalArgumentException("Employee record not found."))),
                data -> build(body, data), () -> state.setText("If the form did not load, return and try again."));
    }

    private record FormData(Choices choices, NewEmployee original) {}

    private void build(JPanel body, FormData data) {
        NewEmployee old = data.original();
        JTabbedPane tabs = new JTabbedPane();
        JPanel identity = fields();
        JPanel employment = fields();
        JPanel address = fields();
        JPanel emergency = fields();

        JTextField first = input(identity, "First name", old == null ? null : old.firstName());
        JTextField last = input(identity, "Last name", old == null ? null : old.lastName());
        JTextField email = input(identity, "Email", old == null ? null : old.email());
        JTextField phone = input(identity, "Phone", old == null ? null : old.phone());
        DateRange.DateField dob = new DateRange.DateField(old == null ? null : old.dob());
        identity.add(field("Date of birth (YYYY-MM-DD)", dob));
        JPasswordField ssn = new JPasswordField(16);
        String existingSsn = old == null ? null : old.ssn();
        String ssnLabel = existingSsn == null || existingSsn.length() < 4 ? "SSN"
                : "SSN ending in " + existingSsn.substring(existingSsn.length() - 4) + " (enter only to replace)";
        identity.add(field(ssnLabel, ssn));

        DateRange.DateField hire = new DateRange.DateField(old == null ? null : old.hireDate());
        employment.add(field("Hire date (YYYY-MM-DD)", hire));
        JTextField salary = input(employment, "Salary ($)", old == null ? null : old.salary().toPlainString());
        JComboBox<Choice> job = choice(employment, "Job title", data.choices().jobTitles(), old == null ? 0 : old.jobTitleId());
        JComboBox<Choice> division = choice(employment, "Division", data.choices().divisions(), old == null ? 0 : old.divisionId());
        JTextField street = input(address, "Street", old == null ? null : old.street());
        JComboBox<Choice> city = choice(address, "City", data.choices().cities(), old == null ? 0 : old.cityId());
        JComboBox<Choice> state = choice(address, "State", data.choices().states(), old == null ? 0 : old.stateId());
        JTextField zip = input(address, "ZIP", old == null ? null : old.zip());
        JTextField emergencyName = input(emergency, "Name", old == null ? null : old.emergencyName());
        JTextField emergencyPhone = input(emergency, "Phone", old == null ? null : old.emergencyPhone());
        tabs.addTab("Identity", section(identity));
        tabs.addTab("Employment", section(employment));
        tabs.addTab("Address", section(address));
        tabs.addTab("Emergency contact", section(emergency));

        JLabel heading = text(old == null ? "Employee ID and activation code are generated after saving."
                : old.firstName() + " " + old.lastName() + "  ·  Employee ID " + employeeId, old == null ? 14 : 21, old != null);
        JButton submit = button(old == null ? "Create Employee" : "Save Changes", true);
        JButton cancel = button("Cancel", false);
        cancel.addActionListener(event -> back.run());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.add(cancel);
        footer.add(submit);
        JPanel form = new JPanel(new BorderLayout(0, 12));
        form.add(heading, BorderLayout.NORTH);
        form.add(tabs, BorderLayout.CENTER);
        form.add(footer, BorderLayout.SOUTH);
        body.removeAll();
        body.add(form);
        body.revalidate();
        body.repaint();

        submit.addActionListener(event -> {
            int tab = 0;
            try {
                required("Enter the employee name and email.", first, last, email);
                char[] sensitive = ssn.getPassword();
                String digits;
                try { digits = new String(sensitive).strip(); }
                finally { java.util.Arrays.fill(sensitive, '\0'); }
                if (old != null && digits.isEmpty()) digits = old.ssn();
                if ((old == null || digits != null) && (digits == null || !digits.matches("[0-9]{9}|[0-9]{3}-[0-9]{2}-[0-9]{4}"))) {
                    throw new IllegalArgumentException("Enter a nine-digit SSN.");
                }
                if (old == null) required("Enter the employee phone.", phone);
                LocalDate birth = dob.date();
                if (old == null && birth == null) throw new IllegalArgumentException("Enter the date of birth.");

                tab = 1;
                LocalDate hired = hire.date();
                if (old == null && hired == null) throw new IllegalArgumentException("Enter the hire date.");
                BigDecimal amount = HrPages.number(salary.getText());
                if (amount.signum() < 0 || amount.stripTrailingZeros().scale() > 2) {
                    throw new IllegalArgumentException("Enter a nonnegative salary with up to two decimal places.");
                }
                if (birth != null && hired != null && birth.isAfter(hired)) {
                    tab = 0;
                    throw new IllegalArgumentException("Date of birth must be on or before the hire date.");
                }
                if (old == null && (id(job) == 0 || id(division) == 0)) {
                    throw new IllegalArgumentException("Choose a job title and division.");
                }

                tab = 2;
                if (old == null || id(city) != 0 || id(state) != 0 || !val(street).isEmpty() || !val(zip).isEmpty()) {
                    required("Enter the street and ZIP.", street, zip);
                    if (id(city) == 0 || id(state) == 0) throw new IllegalArgumentException("Choose a city and state.");
                }
                tab = 3;
                if (old == null) required("Enter the emergency contact name and phone.", emergencyName, emergencyPhone);
                NewEmployee employee = new NewEmployee(val(first), val(last), val(email), digits, hired, amount,
                        optional(street), id(city), id(state), optional(zip), birth, optional(phone),
                        optional(emergencyName), optional(emergencyPhone), id(job), id(division));
                work(submit, () -> {
                    if (old == null) return service.add(session, employee);
                    service.update(session, employeeId, old, employee);
                    return null;
                }, invitation -> {
                    Object message = invitation == null ? "Employee updated."
                            : new ActivateAccountDialog.InvitationPanel(invitation);
                    JOptionPane.showMessageDialog(app.frame(), message, title(), JOptionPane.INFORMATION_MESSAGE);
                    saved.run();
                });
            } catch (java.time.format.DateTimeParseException error) {
                tabs.setSelectedIndex(tab);
                error(submit, "Enter the date in YYYY-MM-DD format.");
            } catch (IllegalArgumentException error) {
                tabs.setSelectedIndex(tab);
                error(submit, error.getMessage());
            }
        });
    }

    private static JPanel section(JPanel fields) {
        JPanel section = card(new BorderLayout());
        section.add(fields, BorderLayout.NORTH);
        return section;
    }

    private static JPanel fields() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 16, 12));
        panel.setOpaque(false);
        return panel;
    }

    private static JTextField input(JPanel panel, String label, String value) {
        JTextField input = new JTextField(value == null ? "" : value, 15);
        panel.add(field(label, input));
        return input;
    }

    private static JComboBox<Choice> choice(JPanel panel, String label, List<Choice> choices, int selected) {
        JComboBox<Choice> input = new JComboBox<>(choices.toArray(Choice[]::new));
        input.setSelectedItem(choices.stream().filter(choice -> choice.id() == selected).findFirst().orElse(null));
        panel.add(field(label, input));
        return input;
    }

    private static void required(String message, JTextField... fields) {
        for (JTextField field : fields) {
            if (val(field).isBlank()) throw new IllegalArgumentException(message);
        }
    }

    private static int id(JComboBox<Choice> box) {
        return box.getSelectedItem() instanceof Choice choice ? choice.id() : 0;
    }

    private static String val(JTextField field) { return field.getText().strip(); }
    private static String optional(JTextField field) { return field.getText().isBlank() ? null : val(field); }
    private String title() { return employeeId == null ? "Add Employee" : "Edit Employee"; }
    private String backLabel() { return employeeId == null ? "Back to Dashboard" : "Back to Record"; }
}
