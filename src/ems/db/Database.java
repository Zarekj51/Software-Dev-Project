/* Opens JDBC connections to MySQL using environment settings. */
package ems.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Database {
    /*
     * Connection settings for the machine running EMS:
     * EMS_DB_URL      JDBC URL (jdbc:mysql://host:port/schema)
     * EMS_DB_USER     MySQL connection username
     * EMS_DB_PASSWORD MySQL connection password
     */
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/EMS?allowPublicKeyRetrieval=true";

    private Database() {
    }

    public static Connection open() throws SQLException {
        String url = System.getenv("EMS_DB_URL");
        if (url == null || url.isBlank()) {
            url = DEFAULT_URL;
        }
        return DriverManager.getConnection(
                url, setting("EMS_DB_USER"), setting("EMS_DB_PASSWORD"));
    }

    private static String setting(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new MissingSettingException(name);
        }
        return value;
    }

    public static final class MissingSettingException extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        private MissingSettingException(String name) {
            super("Set " + name + " to connect to MySQL.");
        }
    }
}
