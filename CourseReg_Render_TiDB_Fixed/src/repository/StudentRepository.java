package repository;

import config.DatabaseConnection;
import model.Student;
import java.sql.*;
import java.util.*;

/** Truy xuất dữ liệu Sinh viên trực tiếp từ MySQL qua JDBC. */
public class StudentRepository {

    public static Student parseLine(String line) {
        String[] f = line.split("\\|", -1);
        if (f.length < 5) throw new IllegalArgumentException("Thiếu cột (cần ít nhất 5 cột ngăn bởi dấu |): " + line);
        try {
            String id = f[0].trim().toUpperCase();
            if (id.isEmpty()) throw new IllegalArgumentException("Mã sinh viên đang để trống.");
            if (f[1].isBlank()) throw new IllegalArgumentException("Họ tên đang để trống (mã " + id + ").");
            int max = Integer.parseInt(f[4].trim());
            int min = f.length > 5 && !f[5].isBlank() ? Integer.parseInt(f[5].trim()) : 8;
            if (min < 0 || max < min)
                throw new IllegalArgumentException("Số TC tối thiểu phải >= 0 và không lớn hơn tối đa (mã " + id + ").");
            return new Student(id, f[1].trim(), f[2].trim(), f[3].trim(), max, min);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Cột số bị sai định dạng: " + line);
        }
    }

    public void add(Student s) {
        String sql = "INSERT INTO students(student_id, full_name, class_name, major, min_credits, max_credits) VALUES(?,?,?,?,?,?)";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, s.getId().toUpperCase());
            ps.setString(2, s.getName());
            ps.setString(3, s.getClassName());
            ps.setString(4, s.getMajor());
            ps.setInt(5, s.getMinCredits());
            ps.setInt(6, s.getMaxCredits());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi thêm sinh viên: " + e.getMessage(), e);
        }
    }

    public void update(Student s) {
        String sql = "UPDATE students SET full_name=?, class_name=?, major=?, min_credits=?, max_credits=? WHERE student_id=?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, s.getName());
            ps.setString(2, s.getClassName());
            ps.setString(3, s.getMajor());
            ps.setInt(4, s.getMinCredits());
            ps.setInt(5, s.getMaxCredits());
            ps.setString(6, s.getId().toUpperCase());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi cập nhật sinh viên: " + e.getMessage(), e);
        }
    }

    public boolean remove(String id) {
        if (id == null) return false;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM students WHERE student_id=?")) {
            ps.setString(1, id.trim().toUpperCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi xóa sinh viên: " + e.getMessage(), e);
        }
    }

    public Student findById(String id) {
        if (id == null || id.isBlank()) return null;
        String sql = "SELECT student_id, full_name, class_name, major, min_credits, max_credits FROM students WHERE student_id=?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Student s = new Student(
                        rs.getString("student_id"),
                        rs.getString("full_name"),
                        rs.getString("class_name"),
                        rs.getString("major"),
                        rs.getInt("max_credits"),
                        rs.getInt("min_credits")
                );
                loadRegistrationsFor(con, s);
                return s;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi tìm sinh viên: " + e.getMessage(), e);
        }
    }

    public List<Student> findAll() {
        List<Student> list = new ArrayList<>();
        String sql = "SELECT student_id, full_name, class_name, major, min_credits, max_credits FROM students ORDER BY student_id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Student s = new Student(
                        rs.getString("student_id"),
                        rs.getString("full_name"),
                        rs.getString("class_name"),
                        rs.getString("major"),
                        rs.getInt("max_credits"),
                        rs.getInt("min_credits")
                );
                loadRegistrationsFor(con, s);
                list.add(s);
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi tải danh sách sinh viên: " + e.getMessage(), e);
        }
    }

    private void loadRegistrationsFor(Connection con, Student s) throws SQLException {
        String sql = "SELECT c.*, (SELECT COUNT(*) FROM registrations r2 WHERE r2.course_code = c.course_code) AS reg_cnt " +
                     "FROM registrations r JOIN courses c ON c.course_code = r.course_code " +
                     "WHERE r.student_id = ? ORDER BY r.registration_id";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, s.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    s.getRegistration().add(CourseRepository.mapRow(rs));
                }
            }
        }
    }
}
