/* Holds the employee ID, role, and stored password value for sign-in. */
package ems.auth;

public record UserAccount(int employeeId, Role role, String storedPassword) {
    public enum Role {
        HR_ADMIN,
        EMPLOYEE
    }

    @Override
    public String toString() {
        return "UserAccount[employeeId=" + employeeId + ", role=" + role + "]";
    }
}
