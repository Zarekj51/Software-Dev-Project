/* Retrieves pay statements for the signed-in employee. */
package ems.payroll;

import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import ems.db.Database;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class PayHistoryService {
    public List<PayStatement> findOwnStatements(Session session) throws SQLException {
        if (session == null) {
            throw new SecurityException("Sign in to view your pay history.");
        }

        return findStatements(session.employeeId());
    }

    public List<PayStatement> findForHr(Session session, int employeeId) throws SQLException {
        if (session == null || session.role() != Role.HR_ADMIN) {
            throw new SecurityException("HR administrator access is required.");
        }
        return findStatements(employeeId);
    }

    private List<PayStatement> findStatements(int employeeId) throws SQLException {
        String sql = """
                SELECT pay_date, earnings, fed_tax, fed_med, fed_SS, state_tax, retire_401k, health_care
                FROM payroll
                WHERE empID = ?
                ORDER BY pay_date DESC, payID DESC
                """;
        try (var connection = Database.open(); var statement = connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            try (var rows = statement.executeQuery()) {
                List<PayStatement> statements = new ArrayList<>();
                while (rows.next()) {
                    statements.add(new PayStatement(
                            rows.getObject("pay_date", LocalDate.class), rows.getBigDecimal("earnings"),
                            rows.getBigDecimal("fed_tax"), rows.getBigDecimal("fed_med"),
                            rows.getBigDecimal("fed_SS"), rows.getBigDecimal("state_tax"),
                            rows.getBigDecimal("retire_401k"), rows.getBigDecimal("health_care")));
                }
                return statements;
            }
        }
    }

    public record PayStatement(LocalDate date, BigDecimal earnings, BigDecimal federalTax,
                               BigDecimal medicare, BigDecimal socialSecurity, BigDecimal stateTax,
                               BigDecimal retirement, BigDecimal healthCare) {
    }
}
