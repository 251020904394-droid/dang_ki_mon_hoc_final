package main;

import config.DatabaseConnection;
import repository.*;
import model.DataSnapshot;
import utils.AppPaths;
import utils.BinaryDataStore;
import java.nio.file.Path;
import service.*;
import java.sql.Connection;

/** Điểm khởi chạy chính: Kiểm tra kết nối MySQL và mở Web Server đăng ký môn học. */
public class Main {
    public static void main(String[] args) throws Exception {
        System.out.println("Đang kết nối MySQL (" + DatabaseConnection.getUrl() + ")...");
        try (Connection con = DatabaseConnection.getConnection()) {
            System.out.println("Kết nối MySQL thành công!");
        } catch (Exception e) {
            System.err.println("LỖI KẾT NỐI MYSQL: " + e.getMessage());
            System.err.println("Hãy chắc chắn MySQL Server đang chạy, đã chạy file database/course_registration.sql và cấu hình đúng DB_USER / DB_PASSWORD.");
            throw e;
        }

        CourseRepository cr = new CourseRepository();
        StudentRepository sr = new StudentRepository();
        RegistrationRepository rr = new RegistrationRepository();
        AccountRepository ar = new AccountRepository();

        // Sao lưu dữ liệu hiện có từ MySQL sang file nhị phân để đáp ứng yêu cầu File IO.
        Path binaryFile = AppPaths.base().resolve("data").resolve("system.dat");
        DataSnapshot snapshot = new DataSnapshot(sr.findAll(), cr.findAll());
        BinaryDataStore.save(snapshot, binaryFile.toString());
        DataSnapshot verifiedSnapshot = BinaryDataStore.load(binaryFile.toString(), DataSnapshot.class);
        System.out.println("Đã sao lưu/đọc dữ liệu nhị phân: "
                + verifiedSnapshot.getStudents().size() + " sinh viên, "
                + verifiedSnapshot.getCourses().size() + " môn học.");

        RegistrationService reg = new RegistrationService(sr, cr, rr);
        AdminService admin = new AdminService(cr, sr, ar);
        AuthService auth = new AuthService(sr, ar);

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        new WebServer(reg, admin, auth, cr, sr, rr, ar).start(port);
    }
}
