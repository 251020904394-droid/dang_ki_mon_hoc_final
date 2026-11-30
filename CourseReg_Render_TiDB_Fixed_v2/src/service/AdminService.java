package service;

import exception.RegistrationException;
import model.*;
import repository.*;
import java.util.*;

/** Quản lý dữ liệu nhà trường trực tiếp trên MySQL. */
public class AdminService {
    public static class ImportResult {
        private final int added;
        private final List<String> errors;
        public ImportResult(int added, List<String> errors) { this.added = added; this.errors = new ArrayList<>(errors); }
        public int getAdded() { return added; }
        public List<String> getErrors() { return Collections.unmodifiableList(errors); }
    }

    private final CourseRepository courseRepo;
    private final StudentRepository studentRepo;
    private final AccountRepository accountRepo;

    public AdminService(CourseRepository cr, StudentRepository sr, AccountRepository ar) {
        this.courseRepo = cr;
        this.studentRepo = sr;
        this.accountRepo = ar;
    }

    public ImportResult importCourses(String text) {
        List<String> errors = new ArrayList<>();
        int added = 0, lineNo = 0;
        for (String raw : text.split("\\R")) {
            lineNo++;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                Course c = CourseRepository.parseLine(line);
                if (courseRepo.findByCode(c.getCode()) != null)
                    throw new IllegalArgumentException("Mã môn " + c.getCode() + " đã tồn tại trong MySQL.");
                courseRepo.add(c);
                added++;
            } catch (Exception e) {
                errors.add("Dòng " + lineNo + ": " + e.getMessage());
            }
        }
        return new ImportResult(added, errors);
    }

    public ImportResult importStudents(String text) {
        List<String> errors = new ArrayList<>();
        int added = 0, lineNo = 0;
        for (String raw : text.split("\\R")) {
            lineNo++;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                Student s = StudentRepository.parseLine(line);
                if (studentRepo.findById(s.getId()) != null)
                    throw new IllegalArgumentException("Mã sinh viên " + s.getId() + " đã tồn tại trong MySQL.");
                studentRepo.add(s);
                accountRepo.createStudentAccount(s.getId(), "123", s.getId());
                added++;
            } catch (Exception e) {
                errors.add("Dòng " + lineNo + ": " + e.getMessage());
            }
        }
        return new ImportResult(added, errors);
    }

    public void updateCourse(String code, String name, int credits, String lecturer, int maxStudents, long tuitionFee) throws RegistrationException {
        Course c = courseRepo.findByCode(code);
        if (c == null) throw new RegistrationException("Môn học '" + code + "' không tồn tại.");
        if (name == null || name.isBlank() || credits <= 0 || maxStudents <= 0 || maxStudents < c.getEnrolled() || tuitionFee < 0)
            throw new RegistrationException("Thông tin cập nhật không hợp lệ hoặc sĩ số tối đa nhỏ hơn số đã đăng ký.");
        c.setName(name.trim());
        c.setCredits(credits);
        c.setLecturerName(lecturer == null ? "" : lecturer.trim());
        c.setMaxStudents(maxStudents);
        c.setTuitionFee(tuitionFee);
        courseRepo.update(c);
    }

    public void updateStudent(String id, String name, String className, String major, int minCredits, int maxCredits) throws RegistrationException {
        Student s = studentRepo.findById(id);
        if (s == null) throw new RegistrationException("Sinh viên '" + id + "' không tồn tại.");
        if (name == null || name.isBlank() || minCredits < 0 || maxCredits < minCredits || maxCredits < s.getRegistration().getTotalCredits())
            throw new RegistrationException("Thông tin cập nhật không hợp lệ hoặc giới hạn tín chỉ thấp hơn số tín chỉ đã đăng ký.");
        s.setName(name.trim());
        s.setClassName(className == null ? "" : className.trim());
        s.setMajor(major == null ? "" : major.trim());
        s.setMinCredits(minCredits);
        s.setMaxCredits(maxCredits);
        studentRepo.update(s);
    }

    public void deleteCourse(String code) throws RegistrationException {
        if (!courseRepo.remove(code))
            throw new RegistrationException("Môn học '" + code + "' không tồn tại.");
    }

    public void deleteStudent(String id) throws RegistrationException {
        if (!studentRepo.remove(id))
            throw new RegistrationException("Sinh viên '" + id + "' không tồn tại.");
    }
}
