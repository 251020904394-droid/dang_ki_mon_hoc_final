package service;

import exception.RegistrationException;
import model.*;
import repository.*;
import java.util.*;

/** Nghiệp vụ đăng ký / hủy môn học (MySQL + JDBC). */
public class RegistrationService {
    private final StudentRepository studentRepo;
    private final CourseRepository courseRepo;
    private final RegistrationRepository regRepo;
    private final List<CourseValidator> validators = new ArrayList<>();

    public RegistrationService(StudentRepository sr, CourseRepository cr, RegistrationRepository rr) {
        this.studentRepo = sr;
        this.courseRepo = cr;
        this.regRepo = rr;
        validators.add(new DuplicateValidator());
        validators.add(new CapacityValidator());
        validators.add(new CreditLimitValidator());
        validators.add(new ScheduleConflictValidator());
    }

    public String register(String studentId, String courseCode) throws RegistrationException {
        Student s = findStudent(studentId);
        Course c = courseRepo.findByCode(courseCode);
        if (c == null) throw new RegistrationException("Môn học '" + courseCode + "' không tồn tại.");
        for (CourseValidator v : validators) v.validate(s, c);
        regRepo.insert(s.getId(), c.getCode());
        s.getRegistration().add(c);
        return "Đăng ký thành công môn " + c.getCode() + " - " + c.getName()
                + " (tổng " + s.getRegistration().getTotalCredits() + " TC).";
    }

    public String cancel(String studentId, String courseCode) throws RegistrationException {
        Student s = findStudent(studentId);
        Course c = courseRepo.findByCode(courseCode);
        if (c == null) throw new RegistrationException("Môn học '" + courseCode + "' không tồn tại.");
        if (!s.getRegistration().contains(c.getCode()))
            throw new RegistrationException("Bạn chưa đăng ký môn " + c.getCode() + " nên không thể hủy.");
        if (regRepo.findPaidCourseCodes(s.getId()).contains(c.getCode().toUpperCase()))
            throw new RegistrationException("Môn " + c.getCode() + " đã được xác nhận đóng học phí (PAID), không thể tự hủy.");
        regRepo.delete(s.getId(), c.getCode());
        s.getRegistration().remove(c.getCode());
        return "Hủy thành công môn " + c.getCode() + " - " + c.getName()
                + " (còn " + s.getRegistration().getTotalCredits() + " TC).";
    }

    public String creditStatus(Student s) {
        int total = s.getRegistration().getTotalCredits();
        if (total < s.getMinCredits())
            return "Chưa đủ tối thiểu: " + total + "/" + s.getMinCredits() + " TC (thiếu " + (s.getMinCredits() - total) + " TC)";
        return "Đạt yêu cầu: " + total + " TC (tối thiểu " + s.getMinCredits() + ", tối đa " + s.getMaxCredits() + ")";
    }

    public Student findStudent(String id) throws RegistrationException {
        Student s = studentRepo.findById(id);
        if (s == null) throw new RegistrationException("Sinh viên '" + id + "' không tồn tại.");
        return s;
    }
}
