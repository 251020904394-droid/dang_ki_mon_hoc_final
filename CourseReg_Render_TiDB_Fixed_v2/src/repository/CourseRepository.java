package repository;

import config.DatabaseConnection;
import model.*;
import java.sql.*;
import java.util.*;

/** Truy xuất dữ liệu Lớp học phần trực tiếp từ MySQL qua JDBC. */
public class CourseRepository {

    public static Course parseLine(String line) {
        String[] f = line.split("\\|", -1);
        if (f.length < 9)
            throw new IllegalArgumentException("Thiếu cột (cần ít nhất 9 cột ngăn bởi dấu |): " + line);
        try {
            String code = f[0].trim().toUpperCase();
            if (code.isEmpty()) throw new IllegalArgumentException("Mã môn học đang để trống.");
            if (f[1].isBlank()) throw new IllegalArgumentException("Tên môn học đang để trống (mã " + code + ").");
            int credits = Integer.parseInt(f[2].trim());
            int max = Integer.parseInt(f[4].trim());
            int seed = Integer.parseInt(f[5].trim());
            int start = Integer.parseInt(f[7].trim());
            int end = Integer.parseInt(f[8].trim());
            if (credits <= 0) throw new IllegalArgumentException("Số tín chỉ phải > 0 (mã " + code + ").");
            if (max <= 0) throw new IllegalArgumentException("Sĩ số tối đa phải > 0 (mã " + code + ").");
            if (seed < 0 || seed > max) throw new IllegalArgumentException("Số đã đăng ký sẵn phải từ 0 đến sĩ số tối đa (mã " + code + ").");
            if (start < 1 || end > 12 || start > end)
                throw new IllegalArgumentException("Tiết học phải trong khoảng 1-12 và bắt đầu <= kết thúc (mã " + code + ").");
            Schedule sch = new Schedule(Schedule.parseDays(f[6]), start, end);
            String type = f.length > 9 && !f[9].isBlank() ? f[9].trim() : "Lý thuyết";
            String sd = f.length > 10 ? f[10].trim() : "";
            String ed = f.length > 11 ? f[11].trim() : "";
            long fee = f.length > 12 && !f[12].isBlank() ? Long.parseLong(f[12].trim()) : credits * 350000L;
            if (fee < 0) throw new IllegalArgumentException("Học phí không được âm (mã " + code + ").");
            return new Course(code, f[1].trim(), credits, f[3].trim(), max, seed, sch, type, sd, ed, fee);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Cột số bị sai định dạng: " + line);
        }
    }

    static Course mapRow(ResultSet rs) throws SQLException {
        Schedule sch = new Schedule(
                Schedule.parseDays(rs.getString("schedule_days")),
                rs.getInt("start_period"),
                rs.getInt("end_period")
        );
        int seed = rs.getInt("seed_enrolled");
        int regCnt = rs.getInt("reg_cnt");
        Course c = new Course(
                rs.getString("course_code"),
                rs.getString("course_name"),
                rs.getInt("credits"),
                rs.getString("lecturer_name"),
                rs.getInt("max_students"),
                seed,
                sch,
                rs.getString("course_type"),
                rs.getString("start_date"),
                rs.getString("end_date"),
                rs.getLong("tuition_fee")
        );
        for (int i = 0; i < regCnt; i++) c.addStudent();
        return c;
    }

    public void add(Course c) {
        String sql = "INSERT INTO courses(course_code, course_name, credits, lecturer_name, max_students, seed_enrolled, " +
                     "schedule_days, start_period, end_period, course_type, start_date, end_date, tuition_fee) " +
                     "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            Schedule s = c.getSchedule();
            ps.setString(1, c.getCode().toUpperCase());
            ps.setString(2, c.getName());
            ps.setInt(3, c.getCredits());
            ps.setString(4, c.getLecturerName());
            ps.setInt(5, c.getMaxStudents());
            ps.setInt(6, c.getSeedEnrolled());
            ps.setString(7, s.daysText());
            ps.setInt(8, s.getStartPeriod());
            ps.setInt(9, s.getEndPeriod());
            ps.setString(10, c.getType());
            ps.setString(11, c.getStartDate());
            ps.setString(12, c.getEndDate());
            ps.setLong(13, c.getTuitionFee());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi thêm môn học: " + e.getMessage(), e);
        }
    }

    public void update(Course c) {
        String sql = "UPDATE courses SET course_name=?, credits=?, lecturer_name=?, max_students=?, tuition_fee=? WHERE course_code=?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setInt(2, c.getCredits());
            ps.setString(3, c.getLecturerName());
            ps.setInt(4, c.getMaxStudents());
            ps.setLong(5, c.getTuitionFee());
            ps.setString(6, c.getCode().toUpperCase());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi cập nhật môn học: " + e.getMessage(), e);
        }
    }

    public boolean remove(String code) {
        if (code == null) return false;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM courses WHERE course_code=?")) {
            ps.setString(1, code.trim().toUpperCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi xóa môn học: " + e.getMessage(), e);
        }
    }

    public Course findByCode(String code) {
        if (code == null || code.isBlank()) return null;
        String sql = "SELECT c.*, (SELECT COUNT(*) FROM registrations r WHERE r.course_code = c.course_code) AS reg_cnt " +
                     "FROM courses c WHERE c.course_code=?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, code.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi tìm môn học: " + e.getMessage(), e);
        }
    }

    public List<Course> findAll() {
        List<Course> list = new ArrayList<>();
        String sql = "SELECT c.*, (SELECT COUNT(*) FROM registrations r WHERE r.course_code = c.course_code) AS reg_cnt " +
                     "FROM courses c ORDER BY c.course_code";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi tải danh sách môn học: " + e.getMessage(), e);
        }
    }

    public List<Course> findAllSortedByCredits() {
        List<Course> list = findAll();
        list.sort(Comparator.comparingInt(Course::getCredits)
                .thenComparing(Course::getName, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public List<Course> search(String keyword) {
        if (keyword == null || keyword.isBlank()) return findAllSortedByCredits();
        String k = "%" + keyword.trim().toLowerCase() + "%";
        List<Course> list = new ArrayList<>();
        String sql = "SELECT c.*, (SELECT COUNT(*) FROM registrations r WHERE r.course_code = c.course_code) AS reg_cnt " +
                     "FROM courses c WHERE LOWER(c.course_code) LIKE ? OR LOWER(c.course_name) LIKE ?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, k);
            ps.setString(2, k);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
            list.sort(Comparator.comparingInt(Course::getCredits)
                    .thenComparing(Course::getName, String.CASE_INSENSITIVE_ORDER));
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi MySQL khi tìm kiếm môn học: " + e.getMessage(), e);
        }
    }
}
