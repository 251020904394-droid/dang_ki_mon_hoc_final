HỆ THỐNG ĐĂNG KÝ MÔN HỌC & QUẢN LÝ HỌC PHÍ (100% MySQL + JDBC + Web Phân Quyền)

1. YÊU CẦU MÔI TRƯỜNG
- JDK 17 trở lên và MySQL Server 8.0+
- IntelliJ IDEA (mở theo file pom.xml để Maven tự tải mysql-connector-j)

2. HƯỚNG DẪN CHẠY NHANH (4 BƯỚC)
- Bước 1: Mở MySQL Workbench (hoặc phpMyAdmin), mở file database/course_registration.sql và chạy toàn bộ (Execute) để tạo database course_registration cùng dữ liệu mẫu.
- Bước 2: Mở IntelliJ IDEA -> File -> Open -> chọn file CourseReg/pom.xml (chọn Open as Project) và đợi Maven tải xong thư viện MySQL.
- Bước 3: Nếu MySQL trên máy có mật khẩu (khác rỗng), vào Run -> Edit Configurations -> Environment variables và thêm:
          DB_USER=root;DB_PASSWORD=mat_khau_mysql_cua_ban
- Bước 4: Mở src/main/Main.java và bấm Run (▶). Server sẽ kết nối MySQL và tự mở trình duyệt tại http://localhost:8080

3. LƯU TRỮ FILE NHỊ PHÂN VÀ SẮP XẾP JAVA
- Khi khởi động thành công và kết nối được MySQL, chương trình tạo bản sao dữ liệu sinh viên, môn học và danh sách đăng ký tại data/system.dat.
- BinaryDataStore.java sử dụng ObjectOutputStream để ghi và ObjectInputStream để đọc đối tượng Java.
- MySQL vẫn là nơi lưu trữ dữ liệu chính; system.dat là bản sao nhị phân phục vụ yêu cầu File IO của bài tập OOP.
- CourseRepository sử dụng Comparator trong Java để sắp xếp môn học theo số tín chỉ tăng dần, sau đó theo tên môn.

4. TÀI KHOẢN ĐĂNG NHẬP MẪU (LƯU TRONG BẢNG accounts CỦA MYSQL)
- Quản trị viên (Nhà trường): ADMIN01 / 123@
- Sinh viên: SV001 / 123, SV002 / 123, SV003 / 123
- Có thể bấm nút "Đổi MK" trên thanh góc phải để đổi mật khẩu (lưu mã hóa SHA-256 trong MySQL).

4. TÍNH NĂNG NÂNG CẤP TRONG BẢN HOÀN CHỈNH
- Toàn bộ Sinh viên, Tài khoản, Môn học, Đăng ký học phần, Hóa đơn & Thanh toán đều lưu trực tiếp 100% trên MySQL qua JDBC.
- Sinh viên đăng ký môn -> vào "Học phí & thanh toán" tạo phiếu thanh toán (PENDING).
- Quản trị viên đăng nhập ADMIN01 -> xem danh sách hóa đơn ngay trên đầu trang quản trị và bấm "Xác nhận đã thu" -> trạng thái chuyển sang Đã thu tiền (PAID/SUCCESS) và khóa hủy môn đã đóng học phí.
