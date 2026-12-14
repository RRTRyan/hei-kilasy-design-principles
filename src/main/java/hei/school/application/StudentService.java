package hei.school.application;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

/** Use cases around students: list them. */
@Service
public class StudentService {

    private final StudentRepository studentRepository;

    public StudentService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    public List<Map<String, Object>> list() {
        return studentRepository.findAll();
    }
}
