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
    public ResponseEntity<Transcript> transcript(@PathVariable long id) {
        return ResponseEntity.ok(transcriptService.build(id)
                .orElseThrow(() -> ApiException.notFound("Étudiant introuvable")));
    }
}
