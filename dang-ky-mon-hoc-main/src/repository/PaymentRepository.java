package repository;

import config.DatabaseConnection;
import model.Course;
import model.RegistrationDetail;
import model.Student;

import java.sql.*;
import java.util.*;

/** Quản lý hóa đơn và giao dịch thanh toán học phí trong MySQL qua JDBC. */
public class PaymentRepository {
    public static class PaymentRecord {
        private final long invoiceId;
        private final long paymentId;
        private final String studentId;
        private final String studentName;
        private final long amount;
        private final String method;
        private final String transactionCode;
        private final String status;
        private final String createdAt;
        private final String paidAt;

        public PaymentRecord(long invoiceId, long paymentId, String studentId, String studentName,
                             long amount, String method, String transactionCode, String status,
                             String createdAt, String paidAt) {
            this.invoiceId = invoiceId;
            this.paymentId = paymentId;
            this.studentId = studentId;
            this.studentName = studentName;
            this.amount = amount;
            this.method = method;
            this.transactionCode = transactionCode;
            this.status = status;
            this.createdAt = createdAt;
            this.paidAt = paidAt;
        }

        public long getInvoiceId() { return invoiceId; }
        public long getPaymentId() { return paymentId; }
        public String getStudentId() { return studentId; }
        public String getStudentName() { return studentName; }
        public long getAmount() { return amount; }
        public String getMethod() { return method; }
        public String getTransactionCode() { return transactionCode; }
        public String getStatus() { return status; }
        public String getCreatedAt() { return createdAt; }
        public String getPaidAt() { return paidAt; }
    }

    public PaymentRecord createPending(Student student, String method) throws SQLException {
        if (!method.equals("BANK_TRANSFER") && !method.equals("CASH") && !method.equals("CARD") && !method.equals("E_WALLET"))
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ.");
        if (student.getRegistration().getDetails().isEmpty())
            throw new IllegalArgumentException("Bạn chưa đăng ký môn học nào.");

        long total = 0;
        for (RegistrationDetail detail : student.getRegistration().getDetails()) {
            total += detail.getCourse().getTuitionFee();
        }
        if (total <= 0) throw new IllegalArgumentException("Tổng học phí phải lớn hơn 0.");

        String txCode = "CR-" + student.getId() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                long invoiceId;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO invoices(student_id, total_amount, status) VALUES(?, ?, 'PENDING')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, student.getId());
                    ps.setLong(2, total);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Không tạo được hóa đơn.");
                        invoiceId = keys.getLong(1);
                    }
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO invoice_details(invoice_id, course_code, course_name_snapshot, credits, tuition_fee) VALUES(?,?,?,?,?)")) {
                    for (RegistrationDetail detail : student.getRegistration().getDetails()) {
                        Course c = detail.getCourse();
                        ps.setLong(1, invoiceId);
                        ps.setString(2, c.getCode());
                        ps.setString(3, c.getName());
                        ps.setInt(4, c.getCredits());
                        ps.setLong(5, c.getTuitionFee());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                long paymentId;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO payments(invoice_id, amount, payment_method, transaction_code, status) VALUES(?,?,?,?,'PENDING')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, invoiceId);
                    ps.setLong(2, total);
                    ps.setString(3, method);
                    ps.setString(4, txCode);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Không tạo được phiếu thanh toán.");
                        paymentId = keys.getLong(1);
                    }
                }
                con.commit();
                return new PaymentRecord(invoiceId, paymentId, student.getId(), student.getName(), total, method, txCode, "PENDING", "", "");
            } catch (Exception e) {
                con.rollback();
                if (e instanceof SQLException) throw (SQLException) e;
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new SQLException(e);
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public PaymentRecord findLatest(String studentId) throws SQLException {
        String sql = "SELECT i.invoice_id, p.payment_id, i.student_id, s.full_name, p.amount, p.payment_method, " +
                     "p.transaction_code, p.status, DATE_FORMAT(i.invoice_date, '%d/%m/%Y %H:%i'), " +
                     "COALESCE(DATE_FORMAT(p.paid_at, '%d/%m/%Y %H:%i'), '') " +
                     "FROM payments p " +
                     "JOIN invoices i ON i.invoice_id = p.invoice_id " +
                     "JOIN students s ON s.student_id = i.student_id " +
                     "WHERE i.student_id = ? ORDER BY p.payment_id DESC LIMIT 1";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return mapRow(rs);
            }
        }
    }

    public List<PaymentRecord> findAllPayments() throws SQLException {
        List<PaymentRecord> list = new ArrayList<>();
        String sql = "SELECT i.invoice_id, p.payment_id, i.student_id, s.full_name, p.amount, p.payment_method, " +
                     "p.transaction_code, p.status, DATE_FORMAT(i.invoice_date, '%d/%m/%Y %H:%i'), " +
                     "COALESCE(DATE_FORMAT(p.paid_at, '%d/%m/%Y %H:%i'), '') " +
                     "FROM payments p " +
                     "JOIN invoices i ON i.invoice_id = p.invoice_id " +
                     "JOIN students s ON s.student_id = i.student_id " +
                     "ORDER BY p.payment_id DESC";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    /** Admin xác nhận đã nhận tiền thanh toán (PENDING -> SUCCESS / PAID). */
    public boolean confirmPaid(long paymentId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                int updated;
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE payments SET status='SUCCESS', paid_at=NOW() WHERE payment_id=? AND status='PENDING'")) {
                    ps.setLong(1, paymentId);
                    updated = ps.executeUpdate();
                }
                if (updated == 0) {
                    con.rollback();
                    return false;
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE invoices i JOIN payments p ON p.invoice_id = i.invoice_id " +
                        "SET i.status='PAID' WHERE p.payment_id=?")) {
                    ps.setLong(1, paymentId);
                    ps.executeUpdate();
                }
                con.commit();
                return true;
            } catch (Exception e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    private PaymentRecord mapRow(ResultSet rs) throws SQLException {
        return new PaymentRecord(
                rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getLong(5), rs.getString(6), rs.getString(7), rs.getString(8),
                rs.getString(9), rs.getString(10)
        );
    }
}
