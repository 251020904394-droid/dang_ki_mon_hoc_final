package config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Kết nối MySQL 8.0+ (Local hoặc Cloud như Aiven / TiDB / Railway) qua JDBC. */
public final class DatabaseConnection {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/course_registration?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8";

    private DatabaseConnection() { }

    public static String getUrl() {
        return System.getenv().getOrDefault("DB_URL", DEFAULT_URL).trim();
    }

    public static String getUser() {
        return System.getenv().getOrDefault("DB_USER", "root").trim();
    }

    public static String getPassword() {
        return System.getenv().getOrDefault("DB_PASSWORD", "").trim();
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(getUrl(), getUser(), getPassword());
    }
}
