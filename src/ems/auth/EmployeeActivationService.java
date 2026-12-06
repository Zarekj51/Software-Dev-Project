package ems.auth;

import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import ems.db.Database;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.HexFormat;

public final class EmployeeActivationService {
    private static final SecureRandom RANDOM = new SecureRandom();

    public record Invitation(int employeeId, String code) {
    }

    // The caller holds the employee row lock and commits the invitation with the employee record.
    public static Invitation issue(Connection connection, Session session, int employeeId) throws SQLException {
        if (session == null || session.role() != Role.HR_ADMIN) {
            throw new SecurityException("HR administrator access is required.");
        }

        try (var check = connection.prepareStatement("SELECT 1 FROM user_accounts WHERE empID = ?")) {
            check.setInt(1, employeeId);
            try (var rows = check.executeQuery()) {
                if (rows.next()) {
                    throw new IllegalArgumentException("This employee already has a sign-in account.");
                }
            }
        }
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String code = HexFormat.of().formatHex(bytes);
        String sql = """
                INSERT INTO employee_activations (empID, code_hash, expires_at)
                VALUES (?, ?, CURRENT_TIMESTAMP + INTERVAL 7 DAY) AS invitation
                ON DUPLICATE KEY UPDATE code_hash = invitation.code_hash, expires_at = invitation.expires_at
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            statement.setBytes(2, digest(code));
            statement.executeUpdate();
        }
        return new Invitation(employeeId, code);
    }

    public void activate(int employeeId, String code, String username, char[] password) throws SQLException {
        if (employeeId <= 0 || !code.matches("[0-9a-fA-F]{32}")) {
            throw invalidCode();
        }
        if (!username.matches("[A-Za-z0-9._-]{3,80}")) {
            throw new IllegalArgumentException("Use 3 to 80 letters, numbers, periods, underscores, or hyphens for your username.");
        }
        if (password.length < 12 || password.length > 128) {
            throw new IllegalArgumentException("Choose a password between 12 and 128 characters.");
        }

        String consume = """
                DELETE FROM employee_activations
                WHERE empID = ? AND code_hash = ? AND expires_at > CURRENT_TIMESTAMP
                """;
        String create = """
                INSERT INTO user_accounts (username, password_hash, role, empID)
                VALUES (?, ?, 'EMPLOYEE', ?)
                """;
        try (var connection = Database.open()) {
            connection.setAutoCommit(false);
            try (var lock = connection.prepareStatement("SELECT empID FROM employees WHERE empID = ? FOR UPDATE");
                 var invitation = connection.prepareStatement(consume);
                 var account = connection.prepareStatement(create)) {
                lock.setInt(1, employeeId);
                try (var rows = lock.executeQuery()) {
                    if (!rows.next()) {
                        throw invalidCode();
                    }
                }
                invitation.setInt(1, employeeId);
                invitation.setBytes(2, digest(code.toLowerCase(java.util.Locale.ROOT)));
                if (invitation.executeUpdate() != 1) {
                    throw invalidCode();
                }

                account.setString(1, username);
                account.setString(2, PasswordVerifier.hash(password));
                account.setInt(3, employeeId);
                account.executeUpdate();
                connection.commit();
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                    throw error;
                }
                if (error instanceof SQLIntegrityConstraintViolationException && ((SQLException) error).getErrorCode() == 1062) {
                    throw new IllegalArgumentException("That username is taken or this employee already has an account.", error);
                }
                throw error;
            }
        }
    }

    private static IllegalArgumentException invalidCode() {
        return new IllegalArgumentException("That employee ID and activation code do not match an active invitation.");
    }

    private static byte[] digest(String code) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable.", error);
        }
    }
}
