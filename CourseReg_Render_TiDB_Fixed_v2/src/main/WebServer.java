package main;

import com.sun.net.httpserver.*;
import exception.RegistrationException;
import model.*;
import repository.*;
import service.*;
import utils.AppPaths;
import utils.Json;
import java.awt.Desktop;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Web server: phục vụ giao diện web/ và các API JSON kết nối trực tiếp MySQL. */
public class WebServer {
    private static final Path WEB = AppPaths.web().toAbsolutePath().normalize();
    private static final String NOT_LOGGED_IN =
            "{\"ok\":false,\"auth\":false,\"message\":\"Phiên đăng nhập đã hết hạn, hãy đăng nhập lại.\"}";
    private static final String FORBIDDEN =
            "{\"ok\":false,\"forbidden\":true,\"message\":\"Bạn không có quyền truy cập chức năng quản trị.\"}";

    private final RegistrationService reg;
    private final AdminService admin;
    private final AuthService auth;
    private final CourseRepository courseRepo;
    private final StudentRepository studentRepo;
    private final RegistrationRepository regRepo;
    private final AccountRepository accountRepo;
    private final PaymentRepository paymentRepo = new PaymentRepository();
    private final Map<String, String> sessions = new ConcurrentHashMap<>();

    public WebServer(RegistrationService reg, AdminService admin, AuthService auth, CourseRepository courseRepo,
                     StudentRepository studentRepo, RegistrationRepository regRepo, AccountRepository accountRepo) {
        this.reg = reg;
        this.admin = admin;
        this.auth = auth;
        this.courseRepo = courseRepo;
        this.studentRepo = studentRepo;
        this.regRepo = regRepo;
        this.accountRepo = accountRepo;
    }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.start();
        String url = "http://localhost:" + port;
        System.out.println("Web chạy tại " + url);
        if (System.getenv("PORT") == null && !java.awt.GraphicsEnvironment.isHeadless()) {
            openBrowser(url);
        }
    }

    private void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
                return;
            }
        } catch (Exception ignored) { }
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", url).start();
            } else {
                new ProcessBuilder("xdg-open", url).start();
            }
        } catch (Exception e) {
            System.out.println("Vui lòng mở trình duyệt tại: " + url);
        }
    }

    // ---------- API ----------
    private void handleApi(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            Map<String, String> p = params(ex);
            String body = path.startsWith("/api/admin/import") ? readBody(ex) : "";
            String out;
            synchronized (this) {
                out = dispatch(path, p, body);
            }
            send(ex, 200, "application/json; charset=utf-8", out.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, "application/json; charset=utf-8",
                    Json.result(false, "Lỗi máy chủ: " + e.getMessage()).getBytes(StandardCharsets.UTF_8));
        }
    }

    private String dispatch(String path, Map<String, String> p, String body) {
        try {
            switch (path) {
                case "/api/login-info": return "{\"ok\":true,\"open\":" + auth.isOpenMode() + "}";
                case "/api/login": return login(p);
                default: break;
            }

            String token = p.get("t");
            String principal = token == null ? null : sessions.get(token);
            if (principal == null) return NOT_LOGGED_IN;

            if (path.equals("/api/change-password")) {
                String oldP = p.getOrDefault("oldPass", "");
                String newP = p.getOrDefault("newPass", "");
                if (newP.trim().length() < 3)
                    return Json.result(false, "Mật khẩu mới phải có ít nhất 3 ký tự.");
                boolean ok = accountRepo.changePassword(principal, oldP, newP);
                return ok ? Json.result(true, "Đổi mật khẩu thành công!")
                          : Json.result(false, "Mật khẩu hiện tại không đúng.");
            }

            // Khu vực dành riêng cho ADMIN
            if (path.startsWith("/api/admin/")) {
                if (!"ADMIN".equals(principal)) return FORBIDDEN;
                switch (path) {
                    case "/api/admin/courses": return adminCourses();
                    case "/api/admin/students": return adminStudents();
                    case "/api/admin/payments": return adminPayments();
                    case "/api/admin/confirm-payment": {
                        long pid = Long.parseLong(p.get("paymentId"));
                        boolean ok = paymentRepo.confirmPaid(pid);
                        return ok ? Json.result(true, "Đã xác nhận thanh toán thành công cho giao dịch #" + pid)
                                  : Json.result(false, "Không thể xác nhận giao dịch #" + pid + " (có thể đã được duyệt trước đó).");
                    }
                    case "/api/admin/import-courses": return importJson(admin.importCourses(body));
                    case "/api/admin/import-students": return importJson(admin.importStudents(body));
                    case "/api/admin/update-course":
                        admin.updateCourse(p.get("code"), p.get("name"), Integer.parseInt(p.get("credits")),
                                p.get("lecturer"), Integer.parseInt(p.get("max")), Long.parseLong(p.get("fee")));
                        return Json.result(true, "Đã cập nhật môn học " + p.get("code") + ".");
                    case "/api/admin/update-student":
                        admin.updateStudent(p.get("id"), p.get("name"), p.get("className"), p.get("major"),
                                Integer.parseInt(p.get("min")), Integer.parseInt(p.get("max")));
                        return Json.result(true, "Đã cập nhật sinh viên " + p.get("id") + ".");
                    case "/api/admin/delete-course":
                        admin.deleteCourse(p.get("code"));
                        return Json.result(true, "Đã xóa môn " + p.get("code") + ".");
                    case "/api/admin/delete-student":
                        admin.deleteStudent(p.get("id"));
                        return Json.result(true, "Đã xóa sinh viên " + p.get("id") + ".");
                    case "/api/admin/reload":
                        return Json.result(true, "Đã đồng bộ dữ liệu mới nhất từ MySQL.");
                    default:
                        return Json.result(false, "API quản trị không tồn tại: " + path);
                }
            }

            // Khu vực dành cho Sinh viên
            if ("ADMIN".equals(principal)) {
                return Json.result(false, "Tài khoản quản trị không dùng chức năng của sinh viên.");
            }
            Student s = studentRepo.findById(principal);
            if (s == null) return NOT_LOGGED_IN;

            switch (path) {
                case "/api/me": return studentJson(s);
                case "/api/courses": return coursesJson(s);
                case "/api/register": {
                    String msg = reg.register(s.getId(), p.get("code"));
                    return Json.result(true, msg);
                }
                case "/api/cancel": {
                    String msg = reg.cancel(s.getId(), p.get("code"));
                    return Json.result(true, msg);
                }
                case "/api/payment/latest": return latestPayment(s);
                case "/api/payment/create": return createPayment(s, p.getOrDefault("method", "BANK_TRANSFER"));
                default: return Json.result(false, "API không tồn tại: " + path);
            }
        } catch (RegistrationException e) {
            return Json.result(false, e.getMessage());
        } catch (Exception e) {
            return Json.result(false, "Lỗi xử lý: " + e.getMessage());
        }
    }

    private String latestPayment(Student s) throws Exception {
        PaymentRepository.PaymentRecord r = paymentRepo.findLatest(s.getId());
        if (r == null) return "{\"ok\":true,\"payment\":null}";
        return "{\"ok\":true,\"payment\":" + paymentObjJson(r) + "}";
    }

    private String createPayment(Student s, String method) throws Exception {
        PaymentRepository.PaymentRecord r = paymentRepo.createPending(s, method);
        return "{\"ok\":true,\"payment\":" + paymentObjJson(r) + "}";
    }

    private String adminPayments() throws Exception {
        StringJoiner list = new StringJoiner(",", "[", "]");
        for (PaymentRepository.PaymentRecord r : paymentRepo.findAllPayments()) {
            list.add(paymentObjJson(r));
        }
        return "{\"ok\":true,\"payments\":" + list + "}";
    }

    private String paymentObjJson(PaymentRepository.PaymentRecord r) {
        return "{\"invoiceId\":" + r.getInvoiceId()
                + ",\"paymentId\":" + r.getPaymentId()
                + ",\"studentId\":" + Json.str(r.getStudentId())
                + ",\"studentName\":" + Json.str(r.getStudentName())
                + ",\"amount\":" + r.getAmount()
                + ",\"method\":" + Json.str(r.getMethod())
                + ",\"transactionCode\":" + Json.str(r.getTransactionCode())
                + ",\"status\":" + Json.str(r.getStatus())
                + ",\"createdAt\":" + Json.str(r.getCreatedAt())
                + ",\"paidAt\":" + Json.str(r.getPaidAt()) + "}";
    }

    private String login(Map<String, String> p) throws RegistrationException {
        User u = auth.login(p.getOrDefault("u", ""), p.getOrDefault("p", ""));
        String token = UUID.randomUUID().toString();
        if (u instanceof Admin) {
            sessions.put(token, "ADMIN");
            return "{\"ok\":true,\"role\":\"ADMIN\",\"token\":" + Json.str(token) + ",\"name\":\"Quản trị viên\"}";
        }
        Student s = (Student) u;
        sessions.put(token, s.getId());
        return "{\"ok\":true,\"role\":\"STUDENT\",\"token\":" + Json.str(token) + ",\"name\":" + Json.str(s.getName()) + "}";
    }

    // ---------- JSON ----------
    private String courseJson(Course c, boolean registered, boolean paid) {
        Schedule s = c.getSchedule();
        return "{\"code\":" + Json.str(c.getCode()) + ",\"name\":" + Json.str(c.getName())
                + ",\"credits\":" + c.getCredits() + ",\"tuitionFee\":" + c.getTuitionFee()
                + ",\"lecturer\":" + Json.str(c.getLecturerName())
                + ",\"enrolled\":" + c.getEnrolled() + ",\"max\":" + c.getMaxStudents()
                + ",\"seed\":" + c.getSeedEnrolled()
                + ",\"days\":" + s.getDays() + ",\"start\":" + s.getStartPeriod() + ",\"end\":" + s.getEndPeriod()
                + ",\"schedule\":" + Json.str(s.toString()) + ",\"type\":" + Json.str(c.getType())
                + ",\"startDate\":" + Json.str(c.getStartDate()) + ",\"endDate\":" + Json.str(c.getEndDate())
                + ",\"full\":" + !c.hasSlot() + ",\"registered\":" + registered + ",\"paid\":" + paid + "}";
    }

    private String studentJson(Student s) {
        Set<String> paidCodes = regRepo.findPaidCourseCodes(s.getId());
        StringJoiner mine = new StringJoiner(",", "[", "]");
        for (RegistrationDetail d : s.getRegistration().getDetails()) {
            Course c = d.getCourse();
            mine.add(courseJson(c, true, paidCodes.contains(c.getCode().toUpperCase())));
        }
        return "{\"ok\":true,\"id\":" + Json.str(s.getId()) + ",\"name\":" + Json.str(s.getName())
                + ",\"className\":" + Json.str(s.getClassName()) + ",\"major\":" + Json.str(s.getMajor())
                + ",\"minCredits\":" + s.getMinCredits() + ",\"maxCredits\":" + s.getMaxCredits()
                + ",\"total\":" + s.getRegistration().getTotalCredits() + ",\"meetsMin\":" + s.meetsMinimum()
                + ",\"status\":" + Json.str(reg.creditStatus(s)) + ",\"courses\":" + mine + "}";
    }

    private String coursesJson(Student s) {
        Set<String> paidCodes = regRepo.findPaidCourseCodes(s.getId());
        StringJoiner list = new StringJoiner(",", "[", "]");
        for (Course c : courseRepo.findAllSortedByCredits()) {
            boolean isReg = s.getRegistration().contains(c.getCode());
            list.add(courseJson(c, isReg, paidCodes.contains(c.getCode().toUpperCase())));
        }
        return "{\"ok\":true,\"courses\":" + list + "}";
    }

    private String adminCourses() {
        StringJoiner list = new StringJoiner(",", "[", "]");
        for (Course c : courseRepo.findAllSortedByCredits()) list.add(courseJson(c, false, false));
        return "{\"ok\":true,\"courses\":" + list + "}";
    }

    private String adminStudents() {
        StringJoiner list = new StringJoiner(",", "[", "]");
        for (Student s : studentRepo.findAll())
            list.add("{\"id\":" + Json.str(s.getId()) + ",\"name\":" + Json.str(s.getName())
                    + ",\"className\":" + Json.str(s.getClassName()) + ",\"major\":" + Json.str(s.getMajor())
                    + ",\"minCredits\":" + s.getMinCredits() + ",\"maxCredits\":" + s.getMaxCredits()
                    + ",\"total\":" + s.getRegistration().getTotalCredits() + "}");
        return "{\"ok\":true,\"students\":" + list + "}";
    }

    private String importJson(AdminService.ImportResult r) {
        StringJoiner errs = new StringJoiner(",", "[", "]");
        r.getErrors().forEach(e -> errs.add(Json.str(e)));
        return "{\"ok\":true,\"added\":" + r.getAdded() + ",\"errors\":" + errs + "}";
    }

    // ---------- file tĩnh ----------
    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) path = "/login.html";
        Path f = WEB.resolve(path.substring(1)).normalize();
        if (!f.startsWith(WEB) || !Files.isRegularFile(f)) {
            send(ex, 404, "text/plain; charset=utf-8", ("404 - Không tìm thấy trang: " + path).getBytes(StandardCharsets.UTF_8));
            return;
        }
        send(ex, 200, contentType(f.getFileName().toString()), Files.readAllBytes(f));
    }

    private String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (name.endsWith(".svg")) return "image/svg+xml";
        if (name.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    // ---------- tiện ích ----------
    private Map<String, String> params(HttpExchange ex) {
        Map<String, String> m = new HashMap<>();
        String q = ex.getRequestURI().getRawQuery();
        if (q == null) return m;
        for (String kv : q.split("&")) {
            String[] a = kv.split("=", 2);
            m.put(URLDecoder.decode(a[0], StandardCharsets.UTF_8),
                  a.length > 1 ? URLDecoder.decode(a[1], StandardCharsets.UTF_8) : "");
        }
        return m;
    }

    private String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private void send(HttpExchange ex, int code, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }
}
