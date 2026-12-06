/* Retrieves an EMS account by username. */
package ems.auth;

import ems.db.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public final class UserAccountDao {
    public Optional<UserAccount> findByUsername(String username) throws SQLException {
        String sql = "SELECT empID, role, password_hash FROM user_accounts WHERE username = ?";

        try (Connection connection = Database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new UserAccount(
                        rows.getInt("empID"),
                        UserAccount.Role.valueOf(rows.getString("role")),
                        rows.getString("password_hash")));
            }
        }
    }
}
