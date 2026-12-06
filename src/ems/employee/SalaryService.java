/* Applies HR-approved percentage increases within an inclusive salary range. */
package ems.employee;

import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import ems.db.Database;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

public final class SalaryService {
    public int increase(Session session, BigDecimal minimum, BigDecimal maximum, BigDecimal percentage)
            throws SQLException {
        validate(session, minimum, maximum, percentage);
        String sql = """
                UPDATE employees SET Salary = ROUND(Salary * (1 + ? / 100), 2)
                WHERE Salary BETWEEN ? AND ?
                """;
        try (var connection = Database.open(); var statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, percentage);
            statement.setBigDecimal(2, minimum);
            statement.setBigDecimal(3, maximum);
            return statement.executeUpdate();
        }
    }

    public int countEligible(Session session, BigDecimal minimum, BigDecimal maximum, BigDecimal percentage)
            throws SQLException {
        validate(session, minimum, maximum, percentage);
        String sql = "SELECT COUNT(*) FROM employees WHERE Salary BETWEEN ? AND ?";
        try (var connection = Database.open(); var statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, minimum);
            statement.setBigDecimal(2, maximum);
            try (var rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    public List<SalaryChange> preview(Session session, BigDecimal minimum, BigDecimal maximum,
                                      BigDecimal percentage) throws SQLException {
        validate(session, minimum, maximum, percentage);
        try (var connection = Database.open()) {
            return eligible(connection, minimum, maximum, percentage, false);
        }
    }

    public List<SalaryChange> applyPreview(Session session, BigDecimal minimum, BigDecimal maximum,
                                           BigDecimal percentage, List<SalaryChange> preview) throws SQLException {
        validate(session, minimum, maximum, percentage);
        try (var connection = Database.open()) {
            connection.setAutoCommit(false);
            try {
                List<SalaryChange> matches = eligible(connection, minimum, maximum, percentage, true);
                if (!matches.equals(preview)) {
                    throw new IllegalStateException("The matching records changed. Preview the increase again.");
                }
                try (var update = connection.prepareStatement("UPDATE employees SET Salary = ? WHERE empID = ?")) {
                    for (SalaryChange change : matches) {
                        update.setBigDecimal(1, change.newSalary());
                        update.setInt(2, change.employeeId());
                        update.addBatch();
                    }
                    update.executeBatch();
                }
                connection.commit();
                return matches;
            } catch (SQLException | RuntimeException error) {
                try { connection.rollback(); }
                catch (SQLException rollbackError) { error.addSuppressed(rollbackError); }
                throw error;
            }
        }
    }

    private static List<SalaryChange> eligible(Connection connection, BigDecimal minimum, BigDecimal maximum,
                                               BigDecimal percentage, boolean lock) throws SQLException {
        String sql = """
                SELECT empID, CONCAT_WS(' ', Fname, Lname), Salary, ROUND(Salary * (1 + ? / 100), 2)
                FROM employees WHERE Salary BETWEEN ? AND ? ORDER BY empID
                """ + (lock ? " FOR UPDATE" : "");
        try (var query = connection.prepareStatement(sql)) {
            query.setBigDecimal(1, percentage);
            query.setBigDecimal(2, minimum);
            query.setBigDecimal(3, maximum);
            try (var rows = query.executeQuery()) {
                List<SalaryChange> matches = new ArrayList<>();
                while (rows.next()) {
                    BigDecimal previous = rows.getBigDecimal(3);
                    BigDecimal updated = rows.getBigDecimal(4);
                    if (previous.compareTo(updated) != 0) {
                        matches.add(new SalaryChange(rows.getInt(1), rows.getString(2), previous, updated));
                    }
                }
                return List.copyOf(matches);
            }
        }
    }

    public record SalaryChange(int employeeId, String name, BigDecimal previousSalary, BigDecimal newSalary) {
        public BigDecimal increaseAmount() { return newSalary.subtract(previousSalary); }
    }

    private static void validate(Session session, BigDecimal minimum, BigDecimal maximum, BigDecimal percentage) {
        if (session == null || session.role() != Role.HR_ADMIN) {
            throw new SecurityException("HR administrator access is required.");
        }
        if (minimum.signum() < 0 || maximum.compareTo(minimum) < 0 || percentage.signum() <= 0) {
            throw new IllegalArgumentException("Enter a valid minimum, maximum, and positive percentage.");
        }
    }
}
