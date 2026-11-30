# HƯỚNG DẪN TẠO TRANG WEB RIÊNG (24/7) & NỘP BÀI CHO GIẢNG VIÊN

Bộ mã nguồn này đã được cấu hình sẵn **Dockerfile**, **Maven Fat JAR**, **MySQL Cloud JDBC** và tự động nhận cổng `PORT` để triển khai lên Internet miễn phí.

---

## PHẦN 1: TẠO DATABASE MYSQL ONLINE MIỄN PHÍ (CHẠY 24/7)

1. Truy cập **[https://aiven.io/](https://aiven.io/)** (hoặc **[https://tidbcloud.com/](https://tidbcloud.com/)**), đăng ký tài khoản miễn phí bằng Google hoặc GitHub.
2. Tạo một dịch vụ **MySQL** mới (chọn gói **Free Plan**).
3. Sau khi dịch vụ báo trạng thái **Running**, mở mục **Overview / Connection information** để lấy 4 thông số:
   - **Host** (ví dụ: `mysql-xxxx.aivencloud.com`)
   - **Port** (ví dụ: `12345`)
   - **User** (ví dụ: `avnadmin`)
   - **Password** (bấm biểu tượng con mắt để copy)
4. **Nạp dữ liệu vào MySQL Online:**
   - Mở **MySQL Workbench** trên máy tính -> bấm dấu **`+`** tạo kết nối mới nhập 4 thông số trên -> kết nối vào.
   - Mở file `database/course_registration.sql` trong thư mục dự án và bấm biểu tượng tia sét (**Execute**) để tạo toàn bộ bảng và dữ liệu mẫu (`ADMIN01`, `SV001`, `SV002`, `SV003` và 9 môn học).

---

## PHẦN 2: ĐƯA MÃ NGUỒN LÊN GITHUB

1. Truy cập **[https://github.com/](https://github.com/)** -> bấm **New repository** (đặt tên ví dụ `dang-ky-mon-hoc`, chọn **Public** hoặc **Private**).
2. Tải toàn bộ các file bên trong thư mục **`CourseReg/`** lên repository đó (đảm bảo file `Dockerfile` và `pom.xml` nằm ngay ngoài cùng của repository).

---

## PHẦN 3: PUBLIC THÀNH TRANG WEB RIÊNG TRÊN RENDER.COM

1. Truy cập **[https://render.com/](https://render.com/)**, đăng nhập bằng tài khoản GitHub vừa tạo.
2. Bấm **New +** -> chọn **Web Service** -> chọn repository `dang-ky-mon-hoc` của bạn.
3. Render sẽ tự động nhận diện **Language: Docker**. Bạn chọn gói **Free ($0/month)**.
4. Kéo xuống mục **Environment Variables**, bấm **Add Environment Variable** và thêm đúng **3 biến** sau:
   - **Key:** `DB_URL`  
     **Value:** `jdbc:mysql://<Host>:<Port>/course_registration?useSSL=true&requireSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8`  
     *(Thay `<Host>` và `<Port>` bằng thông số ở Phần 1)*
   - **Key:** `DB_USER`  
     **Value:** `<User ở Phần 1>`
   - **Key:** `DB_PASSWORD`  
     **Value:** `<Password ở Phần 1>`
5. Bấm **Deploy Web Service**. Chờ khoảng 2–3 phút để Render build Docker xong.
6. Khi thấy dòng chữ màu xanh **Live**, bấm vào đường link góc trên (dạng `https://dang-ky-mon-hoc.onrender.com`) — bạn đã có trang web riêng chạy trên cả điện thoại lẫn máy tính!

---

## PHẦN 4: THÔNG TIN TÀI KHOẢN & NỘP BÀI CHO GIẢNG VIÊN

- **Tài khoản Quản trị viên (Nhà trường):** `ADMIN01` / mật khẩu `123@`
- **Tài khoản Sinh viên:** `SV001` / `123` (hoặc `SV002` / `123`, `SV003` / `123`)
- **Hồ sơ nộp bài gồm:**
  1. Đường link trang web online + thông tin 2 tài khoản trên để cô vào chấm trực tiếp.
  2. Link GitHub chứa mã nguồn.
  3. Thư mục `docs/` (file báo cáo `.docx` và slide `.pptx` đã điền tên nhóm).
