/* Verifies sign-in credentials and returns the authenticated employee and role. */
package ems.auth;

import java.sql.SQLException;
import java.util.Optional;
import java.util.function.BiPredicate;

public final class SignInService {
    private final UserAccountDao accounts;
    private final BiPredicate<char[], String> passwordMatches;

    public SignInService(UserAccountDao accounts) {
        this(accounts, PasswordVerifier::matches);
    }

    public SignInService(UserAccountDao accounts, BiPredicate<char[], String> passwordMatches) {
        this.accounts = accounts;
        this.passwordMatches = passwordMatches;
    }

    public Optional<Session> signIn(String username, char[] password) throws SQLException {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            return Optional.empty();
        }

        return accounts.findByUsername(username)
                .filter(account -> passwordMatches.test(password, account.storedPassword()))
                .map(account -> new Session(account.employeeId(), account.role()));
    }

    public record Session(int employeeId, UserAccount.Role role) {
    }
}
