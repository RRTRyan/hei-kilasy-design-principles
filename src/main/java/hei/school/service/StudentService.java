package hei.school.service;

import java.util.List;

import org.springframework.stereotype.Service;

import hei.school.repository.StudentRepository;

/** Use cases around students: list them. */
@Service
public class StudentService {

    private final StudentRepository studentRepository;

    public StudentService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    public List<StudentSummary> list() {
        return studentRepository.findAll().stream()
                .map(row -> new StudentSummary(
                        ((Number) row.get("id")).longValue(),
                        (String) row.get("reference"),
                        (String) row.get("full_name"),
                        (String) row.get("email"),
                        (String) row.get("phone"),
                        (String) row.get("cohort")))
                .toList();
    }
}
