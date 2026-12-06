package ems.ui;

import ems.auth.EmployeeActivationService;
import ems.auth.EmployeeActivationService.Invitation;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;

final class ActivateAccountDialog {
    private static final String TITLE = "Activate Account";

    private final JFrame window;
    private final JButton activate;
    private final JButton signIn;

    ActivateAccountDialog(JFrame window, JButton activate, JButton signIn) {
        this.window = window;
        this.activate = activate;
        this.signIn = signIn;
    }

    void open() {
        JTextField id = new JTextField(12);
        JTextField code = new JTextField(32);
        JTextField username = new JTextField(20);
        JPasswordField password = new JPasswordField(20);
        JPasswordField confirmation = new JPasswordField(20);
        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 5));
        fields.add(new JLabel("Enter the employee ID and activation code provided by HR."));
        addField(fields, "Employee ID", id);
        JLabel codeLabel = new JLabel("Activation code");
        codeLabel.setLabelFor(code);
        fields.add(codeLabel);
        JPanel codeInput = new JPanel(new BorderLayout(8, 0));
        codeInput.add(code, BorderLayout.CENTER);
        var paste = new AbstractAction("Paste") {
            @Override
            public void actionPerformed(ActionEvent event) {
                pasteCode(code);
            }
        };
        JButton pasteButton = Pages.button("Paste Code", false);
        pasteButton.addActionListener(paste);
        codeInput.add(pasteButton, BorderLayout.EAST);
        fields.add(codeInput);
        JPopupMenu codeMenu = new JPopupMenu();
        codeMenu.add(paste);
        code.setComponentPopupMenu(codeMenu);
        int shortcutMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        code.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_V, shortcutMask), "pasteActivationCode");
        code.getActionMap().put("pasteActivationCode", paste);
        addField(fields, "Choose username", username);
        addField(fields, "Choose password (at least 12 characters)", password);
        addField(fields, "Confirm password", confirmation);
        while (JOptionPane.showOptionDialog(window, fields, TITLE, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new String[]{"Activate", "Cancel"}, "Activate")
                == JOptionPane.OK_OPTION) {
            int employeeId;
            try {
                employeeId = Integer.parseInt(id.getText().strip());
            } catch (NumberFormatException error) {
                showError("Enter a valid employee ID.");
                continue;
            }

            char[] chosen = password.getPassword();
            char[] repeated = confirmation.getPassword();
            boolean passwordsMatch = Arrays.equals(chosen, repeated);
            Arrays.fill(repeated, '\0');
            password.setText("");
            confirmation.setText("");
            if (!passwordsMatch) {
                Arrays.fill(chosen, '\0');
                showError("The passwords must match.");
                continue;
            }
            submit(employeeId, code.getText().strip(), username.getText().strip(), chosen);
            return;
        }
        password.setText("");
        confirmation.setText("");
    }

    private void pasteCode(JTextField code) {
        try {
            var clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            String value = (String) clipboard.getData(DataFlavor.stringFlavor);
            if (value == null || value.isBlank()) {
                showError("Copy an activation code first.");
                return;
            }
            code.setText(value.strip());
            code.requestFocusInWindow();
        } catch (UnsupportedFlavorException error) {
            showError("Copy an activation code first.");
        } catch (IOException | IllegalStateException | SecurityException error) {
            showError("Could not read the clipboard. Try copying the activation code again.");
        }
    }

    private void submit(int employeeId, String code, String username, char[] password) {
        activate.setEnabled(false);
        signIn.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                try {
                    new EmployeeActivationService().activate(employeeId, code, username, password);
                    return null;
                } finally {
                    Arrays.fill(password, '\0');
                }
            }

            @Override
            protected void done() {
                activate.setEnabled(true);
                signIn.setEnabled(true);
                try {
                    get();
                    JOptionPane.showMessageDialog(window, "Account activated. Sign in with your new username and password.",
                            TITLE, JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException error) {
                    showError(error.getCause() instanceof IllegalArgumentException
                            ? error.getCause().getMessage() : "Could not activate the account. Check the database setup.");
                }
            }
        }.execute();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(window, message, TITLE, JOptionPane.ERROR_MESSAGE);
    }

    private static void addField(JPanel panel, String text, JComponent field) {
        JLabel label = new JLabel(text);
        label.setLabelFor(field);
        panel.add(label);
        panel.add(field);
    }

    static final class InvitationPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        InvitationPanel(Invitation invitation) {
            super(new GridLayout(0, 1, 0, 6));
            add(new JLabel("Give the employee this code and employee ID " + invitation.employeeId() + "."));
            JTextField code = new JTextField(invitation.code(), 32);
            code.setEditable(false);
            addField(this, "One-time activation code", code);
            JButton copy = Pages.button("Copy Activation Code", false);
            add(copy);
            JLabel status = Pages.muted(" ");
            add(status);
            copy.addActionListener(event -> {
                try {
                    Toolkit.getDefaultToolkit().getSystemClipboard()
                            .setContents(new StringSelection(invitation.code()), null);
                    status.setText("Activation code copied.");
                } catch (IllegalStateException | SecurityException error) {
                    status.setText("Clipboard unavailable. Try again or copy the selected code.");
                    code.requestFocusInWindow();
                    code.selectAll();
                }
            });
            add(new JLabel("The code expires in 7 days. The employee can use it to choose their sign-in details."));
        }
    }
}
