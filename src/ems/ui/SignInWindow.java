package ems.ui;

import ems.auth.SignInService;
import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import ems.auth.UserAccountDao;
import java.awt.*;
import java.util.Arrays;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import static ems.ui.Pages.*;

public final class SignInWindow {
    private final JFrame window = new JFrame("Employee Management System");
    private final SignInService service = new SignInService(new UserAccountDao());
    private final ImageIcon icon = EmsTheme.logo(false, 42);
    private final ImageIcon wordmark = EmsTheme.logo(true, 270);

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            EmsTheme.install();
            new SignInWindow().open();
        });
    }

    private void open() {
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setMinimumSize(new Dimension(720, 500));
        window.setSize(900, 580);
        window.setLocationRelativeTo(null);
        if (icon != null) window.setIconImage(icon.getImage());
        showForm();
        window.setVisible(true);
    }

    private void showForm() {
        JTextField username = new JTextField(23);
        JPasswordField password = new JPasswordField(23);
        JLabel status = muted(" ");
        JButton signIn = button("Sign in", true);
        JButton activate = button("Activate Account", false);
        activate.addActionListener(event -> new ActivateAccountDialog(window, activate, signIn).open());
        signIn.addActionListener(event -> {
            String login = username.getText().strip();
            char[] secret = password.getPassword();
            if (login.isEmpty() || secret.length == 0) {
                Arrays.fill(secret, '\0');
                status.setText("Enter your username and password.");
                (login.isEmpty() ? username : password).requestFocusInWindow();
                return;
            }
            password.setText("");
            status.setText("Signing in…");
            activate.setEnabled(false);
            work(signIn, () -> {
                try { return service.signIn(login, secret); }
                finally { Arrays.fill(secret, '\0'); }
            }, result -> {
                if (result.isPresent()) dashboard(result.get());
                else {
                    status.setText("Invalid username or password.");
                    password.requestFocusInWindow();
                }
            }, () -> {
                activate.setEnabled(true);
                if ("Signing in…".equals(status.getText())) status.setText(" ");
            });
        });

        JPanel brand = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setPaint(new GradientPaint(0, 0, new Color(0x1B4650), getWidth(), getHeight(), new Color(0x242F40)));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.dispose();
            }
        };
        JPanel brandContent = vertical();
        JLabel logo = new JLabel(wordmark);
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        brandContent.add(logo);
        brandContent.add(Box.createVerticalStrut(22));
        JLabel brandTitle = text("Employee Management System", 18, true);
        brandTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        brandContent.add(brandTitle);
        brand.add(brandContent);

        JPanel form = vertical();
        form.setBorder(new EmptyBorder(20, 26, 20, 26));
        add(form, text("Sign in", 36, true));
        add(form, muted("Sign in to your employee account."));
        form.add(Box.createVerticalStrut(22));
        add(form, field("Username", username));
        form.add(Box.createVerticalStrut(14));
        add(form, field("Password", password));
        form.add(Box.createVerticalStrut(20));
        signIn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        add(form, signIn);
        form.add(Box.createVerticalStrut(12));
        JPanel activation = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        activation.setOpaque(false);
        activation.add(muted("First time here?"));
        activation.add(activate);
        add(form, activation);
        add(form, status);
        JPanel formArea = new JPanel(new GridBagLayout());
        formArea.add(form);
        JPanel split = new JPanel(new GridBagLayout());
        GridBagConstraints position = new GridBagConstraints();
        position.fill = GridBagConstraints.BOTH;
        position.weighty = 1;
        position.weightx = .42;
        split.add(brand, position);
        position.gridx = 1;
        position.weightx = .58;
        split.add(formArea, position);
        show(split, signIn);
        SwingUtilities.invokeLater(username::requestFocusInWindow);
    }

    void dashboard(Session session) {
        EmployeePages employee = new EmployeePages(this, session);
        HrPages hr = new HrPages(this, session);
        JPanel content = vertical();
        String account = (session.role() == Role.HR_ADMIN ? "HR administrator" : "Employee")
                + "  ·  Employee ID " + session.employeeId();
        add(content, muted(account));
        content.add(Box.createVerticalStrut(20));
        add(content, text("Employee tools", 20, true));
        content.add(Box.createVerticalStrut(10));
        add(content, tiles(new JButton[]{
            tile("My Profile", "View your information", "◉", employee::profile, false),
            tile("My Pay History", "View your statements", "▤", () -> employee.payHistory(null), false),
            tile("New Hires", "Find hires by date", "＋", employee::newHires, false),
            tile("Employee Directory", "Search employee records", "⌕", () -> hr.search(false), false)}));
        if (session.role() == Role.HR_ADMIN) {
            content.add(Box.createVerticalStrut(20));
            add(content, text("HR tools", 20, true));
            content.add(Box.createVerticalStrut(10));
            add(content, tiles(new JButton[]{
                tile("Find Employees", "Search and manage records", "⌕", () -> hr.search(true), false),
                tile("Add Employee", "Create an employee record", "＋", () -> hr.edit(null, () -> dashboard(session)), true),
                tile("Salary Increase", "Preview and apply increases", "↑", hr::salary, false),
                tile("HR Reports", "View management reports", "▥", hr::reports, false)}));
        }
        content.add(Box.createVerticalGlue());
        page("Employee Dashboard", "Sign out", this::showForm, content);
    }

    private static JPanel tiles(JButton[] tiles) {
        JPanel panel = new JPanel(new GridLayout(1, 4, 10, 0));
        panel.setOpaque(false);
        for (JButton tile : tiles) panel.add(tile);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        return panel;
    }

    private static JButton tile(String name, String description, String symbol, Runnable open, boolean primary) {
        JButton tile = button("<html><center><span style='font-size:18px'>" + symbol
                + "</span><br>" + name + "<br><span style='font-weight:normal;font-size:10px'>"
                + description + "</span></center></html>", primary);
        tile.getAccessibleContext().setAccessibleName(name);
        tile.addActionListener(event -> open.run());
        return tile;
    }

    Runnable returnToPage() {
        JPanel content = (JPanel) window.getContentPane();
        return () -> show(content, null);
    }

    JFrame frame() { return window; }

    void page(String title, String backLabel, Runnable back, JComponent body) {
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBorder(new EmptyBorder(16, 22, 18, 22));
        JPanel header = new JPanel(new BorderLayout(12, 0));
        if (icon != null) header.add(new JLabel(icon), BorderLayout.WEST);
        header.add(text(title, 26, true), BorderLayout.CENTER);
        JButton navigation = button(backLabel, false);
        navigation.addActionListener(event -> back.run());
        header.add(navigation, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        show(root, null);
    }

    private void show(JPanel panel, JButton defaultButton) {
        window.setContentPane(panel);
        window.getRootPane().setDefaultButton(defaultButton);
        window.revalidate();
        window.repaint();
    }
}
