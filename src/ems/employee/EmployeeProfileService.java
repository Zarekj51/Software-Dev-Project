/* Authorizes personal and HR employee profile lookups. */
package ems.employee;

import ems.auth.SignInService.Session;
import ems.auth.UserAccount.Role;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

public final class EmployeeProfileService {
    private final EmployeeProfileDao profiles = new EmployeeProfileDao();

    public Optional<Profile> findOwnProfile(Session session, int requestedId) throws SQLException {
        if (session == null || session.employeeId() != requestedId) {
            throw new SecurityException("You can only view your own profile here.");
        }
        return profiles.findById(session.employeeId());
    }

    public Optional<Profile> findForHr(Session session, int requestedId) throws SQLException {
        requireHr(session);
        return profiles.findById(requestedId);
    }

    public List<Match> searchForHr(Session session, SearchField field, String input) throws SQLException {
        requireHr(session);
        return search(field, input);
    }

    public List<Match> searchDirectory(Session session, SearchField field, String input) throws SQLException {
        if (session == null) {
            throw new SecurityException("Sign in to view employee records.");
        }
        return search(field, input);
    }

    private List<Match> search(SearchField field, String input) throws SQLException {
        String value = input.strip();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Enter a search value.");
        }
        return profiles.search(field, switch (field) {
            case ID -> employeeId(value);
            case NAME -> value;
            case DOB -> dateOfBirth(value);
            case SSN -> {
                if (!value.matches("[0-9]{9}|[0-9]{3}-[0-9]{2}-[0-9]{4}")) {
                    throw new IllegalArgumentException("Enter a nine-digit SSN, with or without hyphens.");
                }
                yield value.replace("-", "");
            }
        });
    }

    private static void requireHr(Session session) {
        if (session == null || session.role() != Role.HR_ADMIN) {
            throw new SecurityException("HR administrator access is required.");
        }
    }

    private static int employeeId(String value) {
        try {
            int id = Integer.parseInt(value);
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Enter a valid employee ID.", error);
        }
        throw new IllegalArgumentException("Enter a valid employee ID.");
    }

    private static LocalDate dateOfBirth(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException("Enter a date of birth in YYYY-MM-DD format.", error);
        }
    }

    public enum SearchField {
        ID("Employee ID"), NAME("Name"), DOB("Date of birth (YYYY-MM-DD)"), SSN("SSN");

        private final String label;

        SearchField(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record Match(int employeeId, String firstName, String lastName, String jobTitle, String division,
                        String workEmail) {
        public String fullName() {
            return firstName + " " + lastName;
        }

        @Override
        public String toString() {
            return firstName + " " + lastName + " (ID " + employeeId + ")";
        }
    }

    public record Profile(int employeeId, String firstName, String lastName, String email,
                          LocalDate hireDate, LocalDate dateOfBirth, String phone,
                          String emergencyName, String emergencyPhone, String street,
                          String city, String state, String zip) {
    }
}
