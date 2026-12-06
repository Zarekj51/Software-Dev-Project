/* Finds employees hired within a date range. */
package ems.employee;

import ems.auth.SignInService.Session;
import ems.db.Database;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class NewHireService {
    public List<NewHire> find(Session session, LocalDate start, LocalDate end) throws SQLException {
        if (session == null) {
            throw new SecurityException("Sign in to view new hires.");
        }
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("End date must be on or after the start date.");
        }
        String sql = """
                SELECT empID, Fname, Lname, HireDate
                FROM employees
                WHERE HireDate BETWEEN ? AND ?
                ORDER BY HireDate DESC, Lname, Fname, empID
                """;
        try (var connection = Database.open(); var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, start);
            statement.setObject(2, end);
            try (var rows = statement.executeQuery()) {
                List<NewHire> hires = new ArrayList<>();
                while (rows.next()) {
                    hires.add(new NewHire(rows.getInt("empID"), rows.getString("Fname"),
                            rows.getString("Lname"), rows.getObject("HireDate", LocalDate.class)));
                }
                return hires;
            }
        }
    }

    public HireDates availableDates(Session session) throws SQLException {
        if (session == null) {
            throw new SecurityException("Sign in to view new hires.");
        }
        try (var connection = Database.open();
             var query = connection.prepareStatement("SELECT MIN(HireDate), MAX(HireDate) FROM employees");
             var result = query.executeQuery()) {
            result.next();
            return new HireDates(result.getObject(1, LocalDate.class), result.getObject(2, LocalDate.class));
        }
    }

    public record HireDates(LocalDate first, LocalDate last) {}

    public record NewHire(int employeeId, String firstName, String lastName, LocalDate hireDate) {
    }
}
