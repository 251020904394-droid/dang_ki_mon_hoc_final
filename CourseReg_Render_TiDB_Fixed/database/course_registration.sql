-- ============================================================================
-- DATABASE: course_registration (MySQL 8.0+)
-- Hệ thống Đăng ký Môn học Trực tuyến & Quản lý Học phí (100% MySQL + JDBC)
-- ============================================================================
CREATE DATABASE IF NOT EXISTS course_registration
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE course_registration;

SET FOREIGN_KEY_CHECKS = 0;
DROP VIEW IF EXISTS v_student_tuition;
DROP TABLE IF EXISTS payments;
DROP TABLE IF EXISTS invoice_details;
DROP TABLE IF EXISTS invoices;
DROP TABLE IF EXISTS registrations;
DROP TABLE IF EXISTS accounts;
DROP TABLE IF EXISTS courses;
DROP TABLE IF EXISTS students;
SET FOREIGN_KEY_CHECKS = 1;

-- 1. Bảng Sinh viên
CREATE TABLE students (
    student_id VARCHAR(20) PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    class_name VARCHAR(50) NOT NULL,
    major VARCHAR(120) NOT NULL,
    min_credits INT NOT NULL DEFAULT 8,
    max_credits INT NOT NULL DEFAULT 16,
    CHECK (min_credits >= 0 AND max_credits >= min_credits)
);

-- 2. Bảng Tài khoản đăng nhập (Phân quyền ADMIN / STUDENT)
CREATE TABLE accounts (
    username VARCHAR(50) PRIMARY KEY,
    password VARCHAR(255) NOT NULL,
    role ENUM('ADMIN', 'STUDENT') NOT NULL,
    student_id VARCHAR(20) NULL,
    CONSTRAINT fk_account_student FOREIGN KEY (student_id)
      REFERENCES students(student_id) ON DELETE CASCADE
);

-- 3. Bảng Lớp học phần (đầy đủ lịch học, sĩ số, học phí)
CREATE TABLE courses (
    course_code VARCHAR(20) PRIMARY KEY,
    course_name VARCHAR(200) NOT NULL,
    credits INT NOT NULL,
    lecturer_name VARCHAR(120) NOT NULL,
    max_students INT NOT NULL,
    seed_enrolled INT NOT NULL DEFAULT 0,
    schedule_days VARCHAR(20) NOT NULL DEFAULT '2',
    start_period INT NOT NULL DEFAULT 1,
    end_period INT NOT NULL DEFAULT 3,
    course_type VARCHAR(40) NOT NULL DEFAULT 'Lý thuyết',
    start_date VARCHAR(20) DEFAULT '',
    end_date VARCHAR(20) DEFAULT '',
    tuition_fee BIGINT NOT NULL DEFAULT 0 COMMENT 'Học phí toàn môn (VND)',
    CHECK (credits > 0),
    CHECK (max_students > 0),
    CHECK (seed_enrolled >= 0 AND seed_enrolled <= max_students),
    CHECK (start_period >= 1 AND end_period <= 12 AND start_period <= end_period),
    CHECK (tuition_fee >= 0)
);

-- 4. Bảng Phiếu đăng ký học phần
CREATE TABLE registrations (
    registration_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id VARCHAR(20) NOT NULL,
    course_code VARCHAR(20) NOT NULL,
    registered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_registration_student FOREIGN KEY (student_id)
      REFERENCES students(student_id) ON DELETE CASCADE,
    CONSTRAINT fk_registration_course FOREIGN KEY (course_code)
      REFERENCES courses(course_code) ON DELETE CASCADE,
    UNIQUE KEY uq_student_course (student_id, course_code)
);

-- 5. Bảng Hóa đơn học phí
CREATE TABLE invoices (
    invoice_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id VARCHAR(20) NOT NULL,
    invoice_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    total_amount BIGINT NOT NULL DEFAULT 0,
    status ENUM('UNPAID','PENDING','PAID','CANCELLED') NOT NULL DEFAULT 'PENDING',
    CONSTRAINT fk_invoice_student FOREIGN KEY (student_id)
      REFERENCES students(student_id) ON DELETE CASCADE,
    CHECK (total_amount >= 0)
);

-- 6. Bảng Chi tiết hóa đơn
CREATE TABLE invoice_details (
    invoice_detail_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    course_code VARCHAR(20) NOT NULL,
    course_name_snapshot VARCHAR(200) NOT NULL,
    credits INT NOT NULL,
    tuition_fee BIGINT NOT NULL,
    CONSTRAINT fk_detail_invoice FOREIGN KEY (invoice_id)
      REFERENCES invoices(invoice_id) ON DELETE CASCADE,
    CHECK (credits > 0 AND tuition_fee >= 0)
);

-- 7. Bảng Giao dịch thanh toán
CREATE TABLE payments (
    payment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    payment_method ENUM('BANK_TRANSFER','CASH','CARD','E_WALLET') NOT NULL,
    transaction_code VARCHAR(100) UNIQUE,
    paid_at TIMESTAMP NULL,
    status ENUM('PENDING','SUCCESS','FAILED','REFUNDED') NOT NULL DEFAULT 'PENDING',
    CONSTRAINT fk_payment_invoice FOREIGN KEY (invoice_id)
      REFERENCES invoices(invoice_id) ON DELETE CASCADE,
    CHECK (amount > 0)
);

CREATE INDEX idx_registration_student ON registrations(student_id);
CREATE INDEX idx_invoice_student_status ON invoices(student_id, status);
CREATE INDEX idx_payment_status ON payments(status);

-- ============================================================================
-- DỮ LIỆU MẪU KHỞI TẠO
-- ============================================================================
INSERT INTO students(student_id, full_name, class_name, major, min_credits, max_credits) VALUES
('SV001', 'Nguyễn Văn An', 'CNTT-K19', 'Công nghệ thông tin', 8, 16),
('SV002', 'Trần Thị Bình', 'CNTT-K19', 'Công nghệ thông tin', 8, 16),
('SV003', 'Lê Văn Cường', 'CNTT-K19', 'Công nghệ thông tin', 8, 16);

-- Tài khoản đăng nhập mặc định (mật khẩu lưu SHA-256 hoặc văn bản thuần đều tương thích)
INSERT INTO accounts(username, password, role, student_id) VALUES
('ADMIN01', '123@', 'ADMIN', NULL),
('SV001', '123', 'STUDENT', 'SV001'),
('SV002', '123', 'STUDENT', 'SV002'),
('SV003', '123', 'STUDENT', 'SV003');

-- Danh sách lớp học phần mẫu (học phí mặc định 350.000 VND / tín chỉ)
INSERT INTO courses
(course_code, course_name, credits, lecturer_name, max_students, seed_enrolled, schedule_days, start_period, end_period, course_type, start_date, end_date, tuition_fee)
VALUES
('INT101', 'Lập trình hướng đối tượng', 3, 'ThS. Nguyễn Văn A', 40, 10, '2,4', 1, 3, 'Lý thuyết', '28/09/2026', '06/12/2026', 1050000),
('INT102', 'Cấu trúc dữ liệu và giải thuật', 3, 'TS. Trần Thị B', 40, 25, '2,4', 2, 4, 'Lý thuyết', '28/09/2026', '06/12/2026', 1050000),
('INT103', 'Cơ sở dữ liệu', 3, 'ThS. Lê Văn C', 35, 20, '3,5', 1, 3, 'Lý thuyết', '28/09/2026', '06/12/2026', 1050000),
('INT104', 'Mạng máy tính', 3, 'TS. Phạm Văn D', 40, 15, '3,5', 4, 6, 'Lý thuyết', '28/09/2026', '06/12/2026', 1050000),
('MAT201', 'Toán rời rạc', 2, 'TS. Phạm Văn D', 30, 30, '6', 1, 2, 'Lý thuyết', '28/09/2026', '29/11/2026', 700000),
('ENG101', 'Tiếng Anh 1', 3, 'ThS. Hoàng Thị E', 45, 44, '2,6', 7, 9, 'Lý thuyết', '28/09/2026', '06/12/2026', 1050000),
('PHY101', 'Vật lý đại cương', 3, 'TS. Đỗ Văn F', 40, 5, '6', 3, 5, 'Thực hành', '28/09/2026', '06/12/2026', 1050000),
('POL101', 'Pháp luật đại cương', 2, 'ThS. Vũ Thị G', 80, 60, '7', 1, 3, 'Lý thuyết', '21/09/2026', '29/11/2026', 700000),
('INT201', 'Kỹ thuật số', 3, 'ThS. Bùi Văn H', 40, 20, '3,5', 7, 9, 'Lý thuyết', '21/09/2026', '29/11/2026', 1050000);

-- View tổng hợp học phí sinh viên
CREATE OR REPLACE VIEW v_student_tuition AS
SELECT st.student_id, st.full_name,
       COUNT(r.registration_id) AS registered_courses,
       COALESCE(SUM(c.credits), 0) AS total_credits,
       COALESCE(SUM(c.tuition_fee), 0) AS total_tuition
FROM students st
LEFT JOIN registrations r ON r.student_id = st.student_id
LEFT JOIN courses c ON c.course_code = r.course_code
GROUP BY st.student_id, st.full_name;
