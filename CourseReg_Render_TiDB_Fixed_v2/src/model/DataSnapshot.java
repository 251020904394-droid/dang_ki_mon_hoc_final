package model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Bản sao dữ liệu sinh viên, môn học và đăng ký để lưu trữ nhị phân. */
public class DataSnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    private final ArrayList<Student> students;
    private final ArrayList<Course> courses;

    public DataSnapshot(List<Student> students, List<Course> courses) {
        this.students = new ArrayList<>(students);
        this.courses = new ArrayList<>(courses);
    }

    public List<Student> getStudents() {
        return new ArrayList<>(students);
    }

    public List<Course> getCourses() {
        return new ArrayList<>(courses);
    }
}
