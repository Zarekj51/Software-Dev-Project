/* Retrieves personal profile details for a single employee. */
package ems.employee;

import ems.db.Database;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ems.employee.EmployeeProfileService.Match;
import ems.employee.EmployeeProfileService.SearchField;

final class EmployeeProfileDao {
    List<Match> search(SearchField field, Object value) throws SQLException {
        String condition = switch (field) {
            case ID -> "e.empID = ?";
            case NAME -> "LOCATE(?, CONCAT_WS(' ', e.Fname, e.Lname)) > 0";
            case DOB -> "d.DOB = ?";
            case SSN -> "REPLACE(e.SSN, '-', '') = ?";
        };
        String sql = """
                SELECT e.empID, e.Fname, e.Lname, e.email,
                       (SELECT GROUP_CONCAT(DISTINCT j.job_title ORDER BY j.job_title SEPARATOR ', ')
                        FROM employee_job_titles ej JOIN job_titles j ON j.job_titleID = ej.job_titleID
                        WHERE ej.empID = e.empID) AS titles,
                       (SELECT GROUP_CONCAT(DISTINCT v.Name ORDER BY v.Name SEPARATOR ', ')
                        FROM employee_division ed JOIN division v ON v.divID = ed.divID
                        WHERE ed.empID = e.empID) AS divisions
                FROM employees e
                LEFT JOIN demographics d ON d.empID = e.empID
                WHERE %s
                ORDER BY e.Lname, e.Fname, e.empID
                """.formatted(condition);
        try (var connection = Database.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, value);
            try (var rows = statement.executeQuery()) {
                List<Match> matches = new ArrayList<>();
                while (rows.next()) {
                    matches.add(new Match(rows.getInt("empID"), rows.getString("Fname"), rows.getString("Lname"),
                            rows.getString("titles"), rows.getString("divisions"), rows.getString("email")));
                }
                return matches;
            }
        }
    }

    Optional<EmployeeProfileService.Profile> findById(int employeeId) throws SQLException {
        String sql = """
                SELECT e.empID, e.Fname, e.Lname, e.email, e.HireDate,
                       d.DOB, d.mobilePhone, d.emergencyContactName, d.emergencyContactMobile,
                       a.street, c.cityName, s.stateAbbreviation, a.zip
                FROM employees e
                LEFT JOIN demographics d ON d.empID = e.empID
                LEFT JOIN addresses a ON a.empID = e.empID
                LEFT JOIN cities c ON c.cityID = a.cityID
                LEFT JOIN states s ON s.stateID = a.stateID
                WHERE e.empID = ?
                """;
        try (var connection = Database.open();
             var statement = connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            try (var row = statement.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                return Optional.of(new EmployeeProfileService.Profile(
                        row.getInt("empID"), row.getString("Fname"), row.getString("Lname"),
                        row.getString("email"), row.getObject("HireDate", LocalDate.class),
                        row.getObject("DOB", LocalDate.class), row.getString("mobilePhone"),
                        row.getString("emergencyContactName"), row.getString("emergencyContactMobile"),
                        row.getString("street"), row.getString("cityName"),
                        row.getString("stateAbbreviation"), row.getString("zip")));
            }
        }
    }
}
