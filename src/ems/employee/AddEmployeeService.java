/* Manages employee records and related data in transactions. */
package ems.employee;

import ems.auth.EmployeeActivationService;
import ems.auth.EmployeeActivationService.Invitation;
import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import ems.db.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AddEmployeeService {
    public record Choice(int id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public record Choices(List<Choice> cities, List<Choice> states,
                          List<Choice> jobTitles, List<Choice> divisions) {
    }

    public record NewEmployee(String firstName, String lastName, String email, String ssn,
                              LocalDate hireDate, BigDecimal salary, String street, int cityId,
                              int stateId, String zip, LocalDate dob, String phone,
                              String emergencyName, String emergencyPhone, int jobTitleId,
                              int divisionId) {
    }

    public Choices loadChoices(Session session) throws SQLException {
        requireHr(session);
        try (Connection connection = Database.open()) {
            return new Choices(
                    choices(connection, "SELECT cityID, cityName FROM cities ORDER BY cityName"),
                    choices(connection, "SELECT stateID, stateAbbreviation FROM states ORDER BY stateAbbreviation"),
                    choices(connection, "SELECT job_titleID, job_title FROM job_titles ORDER BY job_title"),
                    choices(connection, "SELECT divID, Name FROM division ORDER BY Name"));
        }
    }

    public Invitation add(Session session, NewEmployee employee) throws SQLException {
        requireHr(session);
        validate(employee);
        return transact(connection -> {
            int id = insertEmployee(connection, employee);
            saveDetails(connection, id, employee, false);
            assign(connection, id, "employee_job_titles", "job_titleID", employee.jobTitleId(), false);
            assign(connection, id, "employee_division", "divID", employee.divisionId(), false);
            return EmployeeActivationService.issue(connection, session, id);
        });
    }

    public boolean hasAccount(Session session, int id) throws SQLException {
        requireHr(session);
        try (var connection = Database.open();
             var query = connection.prepareStatement("SELECT 1 FROM user_accounts WHERE empID = ?")) {
            query.setInt(1, id);
            try (var rows = query.executeQuery()) {
                return rows.next();
            }
        }
    }

    public Invitation issueActivation(Session session, int id) throws SQLException {
        requireHr(session);
        return transact(connection -> {
            lockEmployee(connection, id);
            return EmployeeActivationService.issue(connection, session, id);
        });
    }

    public Optional<NewEmployee> loadForEdit(Session session, int id) throws SQLException {
        requireHr(session);
        String sql = """
                SELECT e.*, a.street, a.cityID, a.stateID, a.zip,
                       d.DOB, d.mobilePhone, d.emergencyContactName, d.emergencyContactMobile,
                       (SELECT MIN(job_titleID) FROM employee_job_titles WHERE empID = e.empID) AS titleID,
                       (SELECT MIN(divID) FROM employee_division WHERE empID = e.empID) AS divisionID
                FROM employees e
                LEFT JOIN addresses a ON a.empID = e.empID
                LEFT JOIN demographics d ON d.empID = e.empID
                WHERE e.empID = ?
                """;
        try (var connection = Database.open(); var statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (var row = statement.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                return Optional.of(new NewEmployee(
                        row.getString("Fname"), row.getString("Lname"), row.getString("email"),
                        row.getString("SSN"), row.getObject("HireDate", LocalDate.class),
                        row.getBigDecimal("Salary"), row.getString("street"), row.getInt("cityID"),
                        row.getInt("stateID"), row.getString("zip"), row.getObject("DOB", LocalDate.class),
                        row.getString("mobilePhone"), row.getString("emergencyContactName"),
                        row.getString("emergencyContactMobile"), row.getInt("titleID"), row.getInt("divisionID")));
            }
        }
    }

    public void update(Session session, int id, NewEmployee original, NewEmployee employee) throws SQLException {
        requireHr(session);
        validateEdit(employee);
        transact(connection -> {
            lockEmployee(connection, id);
            insert(connection, """
                    UPDATE employees SET Fname=?, Lname=?, email=?, HireDate=?, Salary=?, SSN=? WHERE empID=?
                    """, employee.firstName(), employee.lastName(), employee.email(), employee.hireDate(),
                    employee.salary(), employee.ssn(), id);
            saveDetails(connection, id, employee, true);
            if (employee.jobTitleId() != original.jobTitleId()) {
                assign(connection, id, "employee_job_titles", "job_titleID", employee.jobTitleId(), true);
            }
            if (employee.divisionId() != original.divisionId()) {
                assign(connection, id, "employee_division", "divID", employee.divisionId(), true);
            }
            return null;
        });
    }

    public void delete(Session session, int id) throws SQLException {
        requireHr(session);
        if (session.employeeId() == id) {
            throw new IllegalArgumentException("You cannot delete the employee record you are signed in with.");
        }
        transact(connection -> {
            lockEmployee(connection, id);
            for (String table : List.of("payroll", "addresses", "demographics",
                    "employee_job_titles", "employee_division")) {
                insert(connection, "DELETE FROM " + table + " WHERE empID = ?", id);
            }
            insert(connection, "DELETE FROM employees WHERE empID = ?", id);
            return null;
        });
    }

    private static void lockEmployee(Connection connection, int id) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT empID FROM employees WHERE empID = ? FOR UPDATE")) {
            statement.setInt(1, id);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new IllegalArgumentException("No match for employee.");
                }
            }
        }
    }

    private static void saveDetails(Connection connection, int id, NewEmployee employee, boolean editing) throws SQLException {
        if (employee.cityId() > 0 && employee.stateId() > 0) {
            insert(connection, """
                    INSERT INTO addresses (empID, street, cityID, stateID, zip) VALUES (?, ?, ?, ?, ?)
                    """ + (editing ? """
                    AS incoming ON DUPLICATE KEY UPDATE street=incoming.street, cityID=incoming.cityID,
                        stateID=incoming.stateID, zip=incoming.zip
                    """ : ""), id, employee.street(), employee.cityId(), employee.stateId(), employee.zip());
        }
        if (editing || employee.dob() != null || employee.phone() != null || employee.emergencyName() != null
                || employee.emergencyPhone() != null) {
            insert(connection, """
                    INSERT INTO demographics (empID, DOB, mobilePhone, emergencyContactName, emergencyContactMobile)
                    VALUES (?, ?, ?, ?, ?)
                    """ + (editing ? """
                    AS incoming ON DUPLICATE KEY UPDATE DOB=incoming.DOB, mobilePhone=incoming.mobilePhone,
                        emergencyContactName=incoming.emergencyContactName,
                        emergencyContactMobile=incoming.emergencyContactMobile
                    """ : ""), id, employee.dob(), employee.phone(), employee.emergencyName(), employee.emergencyPhone());
        }
    }

    private static void assign(Connection connection, int id, String table, String column,
                               int assignmentId, boolean replace) throws SQLException {
        if (replace) {
            insert(connection, "DELETE FROM " + table + " WHERE empID = ?", id);
        }
        if (assignmentId > 0) {
            insert(connection, "INSERT INTO " + table + " (empID, " + column + ") VALUES (?, ?)", id, assignmentId);
        }
    }

    private static <T> T transact(Transaction<T> transaction) throws SQLException {
        try (Connection connection = Database.open()) {
            connection.setAutoCommit(false);
            try {
                T result = transaction.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    @FunctionalInterface
    private interface Transaction<T> {
        T run(Connection connection) throws SQLException;
    }

    private static int insertEmployee(Connection connection, NewEmployee employee) throws SQLException {
        String sql = "INSERT INTO employees (Fname, Lname, email, HireDate, Salary, SSN) VALUES (?, ?, ?, ?, ?, ?)";
        try (var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, employee.firstName());
            statement.setString(2, employee.lastName());
            statement.setString(3, employee.email());
            statement.setObject(4, employee.hireDate());
            statement.setBigDecimal(5, employee.salary());
            statement.setString(6, employee.ssn());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("MySQL did not return a generated employee ID.");
                }
                return keys.getInt(1);
            }
        }
    }

    private static void insert(Connection connection, String sql, Object... values) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) {
                statement.setObject(index + 1, values[index]);
            }
            statement.executeUpdate();
        }
    }

    private static List<Choice> choices(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            List<Choice> values = new ArrayList<>();
            while (rows.next()) {
                values.add(new Choice(rows.getInt(1), rows.getString(2)));
            }
            return values;
        }
    }

    private static void validate(NewEmployee employee) {
        if (employee.firstName().isBlank() || employee.lastName().isBlank()
                || employee.email().isBlank() || employee.street().isBlank() || employee.zip().isBlank()
                || employee.phone().isBlank() || employee.emergencyName().isBlank()
                || employee.emergencyPhone().isBlank()) {
            throw new IllegalArgumentException("Complete all employee fields.");
        }
        if (!employee.ssn().matches("[0-9]{9}|[0-9]{3}-[0-9]{2}-[0-9]{4}")) {
            throw new IllegalArgumentException("Enter a nine-digit SSN, with or without hyphens.");
        }
        if (employee.salary().signum() < 0 || employee.salary().stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Enter a nonnegative salary with up to two decimal places.");
        }
        if (employee.dob().isAfter(employee.hireDate())) {
            throw new IllegalArgumentException("Date of birth must be on or before the hire date.");
        }
    }

    private static void validateEdit(NewEmployee employee) {
        if (employee.firstName().isBlank() || employee.lastName().isBlank() || employee.email().isBlank()) {
            throw new IllegalArgumentException("Enter the employee name and email.");
        }
        if (employee.ssn() != null && !employee.ssn().matches("[0-9]{9}|[0-9]{3}-[0-9]{2}-[0-9]{4}")) {
            throw new IllegalArgumentException("Enter a nine-digit SSN, with or without hyphens.");
        }
        if (employee.salary().signum() < 0 || employee.salary().stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Enter a nonnegative salary with up to two decimal places.");
        }
        if (employee.hireDate() != null && employee.dob() != null && employee.dob().isAfter(employee.hireDate())) {
            throw new IllegalArgumentException("Date of birth must be on or before the hire date.");
        }
        if (employee.cityId() > 0 || employee.stateId() > 0 || employee.street() != null || employee.zip() != null) {
            if (employee.cityId() <= 0 || employee.stateId() <= 0 || employee.street() == null || employee.zip() == null) {
                throw new IllegalArgumentException("Complete the street, city, state, and ZIP together.");
            }
        }
    }

    private static void requireHr(Session session) {
        if (session == null || session.role() != Role.HR_ADMIN) {
            throw new SecurityException("HR administrator access is required.");
        }
    }
}
