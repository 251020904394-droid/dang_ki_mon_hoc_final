package repository;

import config.DatabaseConnection;
import utils.PasswordUtil;
import java.sql.*;

/** Truy xuất tài khoản đăng nhập từ MySQL qua JDBC. */
public class AccountRepository {

    public boolean isEmpty() {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM accounts");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi kiểm tra tài khoản: " + e.getMessage(), e);
        }
    }

    /** Trả về mã SV hoặc "ADMIN" nếu đúng tài khoản, ngược lại null. */
    public String match(String username, String password) {
        if (username == null || username.isBlank() || password == null) return null;
        String sql = "SELECT password, role, student_id FROM accounts WHERE LOWER(username) = LOWER(?)";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                String stored = rs.getString("password");
                if (!PasswordUtil.matches(password, stored)) return null;
                String role = rs.getString("role");
                if ("ADMIN".equalsIgnoreCase(role)) return "ADMIN";
                return rs.getString("student_id");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi xác thực đăng nhập: " + e.getMessage(), e);
        }
    }

    public void createStudentAccount(String username, String rawPassword, String studentId) {
        String sql = "INSERT IGNORE INTO accounts(username, password, role, student_id) VALUES(?, ?, 'STUDENT', ?)";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username.trim().toUpperCase());
            ps.setString(2, PasswordUtil.sha256(rawPassword));
            ps.setString(3, studentId.trim().toUpperCase());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi tạo tài khoản sinh viên: " + e.getMessage(), e);
        }
    }

    public boolean changePassword(String principal, String oldPass, String newPass) {
        String findSql = "ADMIN".equalsIgnoreCase(principal)
                ? "SELECT username, password FROM accounts WHERE role='ADMIN' LIMIT 1"
                : "SELECT username, password FROM accounts WHERE student_id=? LIMIT 1";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(findSql)) {
            if (!"ADMIN".equalsIgnoreCase(principal)) ps.setString(1, principal);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;
                String uname = rs.getString("username");
                String stored = rs.getString("password");
                if (!PasswordUtil.matches(oldPass, stored)) return false;
                try (PreparedStatement up = con.prepareStatement("UPDATE accounts SET password=? WHERE username=?")) {
                    up.setString(1, PasswordUtil.sha256(newPass));
                    up.setString(2, uname);
                    return up.executeUpdate() > 0;
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi đổi mật khẩu: " + e.getMessage(), e);
        }
    }
}
