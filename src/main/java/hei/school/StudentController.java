package hei.school;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import hei.school.application.StudentService;
import hei.school.application.TranscriptService;

@RestController
public class StudentController {

    @Autowired
    private StudentService studentService;

    @Autowired
    private TranscriptService transcriptService;

    @GetMapping("/students")
    public List<Map<String, Object>> list() {
        return studentService.list();
    }

    @GetMapping("/students/{id}/transcript")
    public ResponseEntity<?> transcript(@PathVariable long id) {
        Map<String, Object> report = transcriptService.build(id);
        if (report == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Étudiant introuvable"));
        }
        return ResponseEntity.ok(report);
    }
}
