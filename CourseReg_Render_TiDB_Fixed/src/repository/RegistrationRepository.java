package repository;

import config.DatabaseConnection;
import java.sql.*;
import java.util.*;

/** Ghi và truy vấn phiếu đăng ký học phần trực tiếp trong MySQL. */
public class RegistrationRepository {

    public void insert(String studentId, String courseCode) {
        String sql = "INSERT INTO registrations(student_id, course_code) VALUES(?, ?)";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId.trim().toUpperCase());
            ps.setString(2, courseCode.trim().toUpperCase());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi lưu đăng ký: " + e.getMessage(), e);
        }
    }

    public boolean delete(String studentId, String courseCode) {
        String sql = "DELETE FROM registrations WHERE student_id=? AND course_code=?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId.trim().toUpperCase());
            ps.setString(2, courseCode.trim().toUpperCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi hủy đăng ký: " + e.getMessage(), e);
        }
    }

    /** Trả về tập mã học phần đã được thanh toán (PAID) của sinh viên. */
    public Set<String> findPaidCourseCodes(String studentId) {
        Set<String> paid = new HashSet<>();
        String sql = "SELECT DISTINCT d.course_code FROM invoice_details d " +
                     "JOIN invoices i ON i.invoice_id = d.invoice_id " +
                     "WHERE i.student_id = ? AND i.status = 'PAID'";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) paid.add(rs.getString(1).toUpperCase());
            }
            return paid;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi kiểm tra học phí đã đóng: " + e.getMessage(), e);
        }
    }
}
