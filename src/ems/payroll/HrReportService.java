/* Provides payroll totals and employee listings for HR administrators. */
package ems.payroll;

import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import ems.db.Database;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public final class HrReportService {
    public enum Group {
        JOB_TITLE("employee_job_titles", "job_titles", "job_titleID", "job_title"),
        DIVISION("employee_division", "division", "divID", "Name");

        private final String links;
        private final String reference;
        private final String id;
        private final String label;

        Group(String links, String reference, String id, String label) {
            this.links = links;
            this.reference = reference;
            this.id = id;
            this.label = label;
        }
    }

    public List<YearMonth> availableMonths(Session session) throws SQLException {
        requireHr(session);
        String sql = """
                SELECT DISTINCT EXTRACT(YEAR_MONTH FROM pay_date) AS pay_month
                FROM payroll WHERE pay_date IS NOT NULL ORDER BY pay_month DESC
                """;
        try (var connection = Database.open(); var query = connection.prepareStatement(sql);
             var rows = query.executeQuery()) {
            List<YearMonth> months = new ArrayList<>();
            while (rows.next()) {
                int month = rows.getInt(1);
                months.add(YearMonth.of(month / 100, month % 100));
            }
            return months;
        }
    }

    public List<PayrollTotal> monthlyPay(Session session, YearMonth month, Group group) throws SQLException {
        requireHr(session);
        String sql = """
                SELECT COALESCE(r.%1$s, 'Unassigned') AS group_name, SUM(p.earnings) AS total_pay
                FROM payroll p
                LEFT JOIN %2$s a ON a.empID = p.empID
                LEFT JOIN %3$s r ON r.%4$s = a.%4$s
                WHERE p.pay_date >= ? AND p.pay_date < ?
                GROUP BY r.%4$s, r.%1$s
                ORDER BY group_name, r.%4$s
                """.formatted(group.label, group.links, group.reference, group.id);
        try (var connection = Database.open(); var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, month.atDay(1));
            statement.setObject(2, month.plusMonths(1).atDay(1));
            try (var rows = statement.executeQuery()) {
                List<PayrollTotal> totals = new ArrayList<>();
                while (rows.next()) {
                    totals.add(new PayrollTotal(rows.getString("group_name"), rows.getBigDecimal("total_pay")));
                }
                return totals;
            }
        }
    }

    public List<EmployeeByTitle> employeesByTitle(Session session) throws SQLException {
        requireHr(session);
        String sql = """
                SELECT COALESCE(t.job_title, 'Unassigned') AS title, e.empID, e.Fname, e.Lname
                FROM employees e
                LEFT JOIN employee_job_titles a ON a.empID = e.empID
                LEFT JOIN job_titles t ON t.job_titleID = a.job_titleID
                ORDER BY title, e.Lname, e.Fname, e.empID
                """;
        try (var connection = Database.open(); var statement = connection.prepareStatement(sql);
             var rows = statement.executeQuery()) {
            List<EmployeeByTitle> employees = new ArrayList<>();
            while (rows.next()) {
                employees.add(new EmployeeByTitle(rows.getString("title"), rows.getInt("empID"),
                        rows.getString("Fname"), rows.getString("Lname")));
            }
            return employees;
        }
    }

    private static void requireHr(Session session) {
        if (session == null || session.role() != Role.HR_ADMIN) {
            throw new SecurityException("HR administrator access is required.");
        }
    }

    public record PayrollTotal(String group, BigDecimal totalPay) {
    }

    public record EmployeeByTitle(String jobTitle, int employeeId, String firstName, String lastName) {
    }
}
