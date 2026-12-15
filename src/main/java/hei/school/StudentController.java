package hei.school;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import hei.school.application.StudentService;
import hei.school.application.TranscriptService;

@RestController
public class StudentController {

    private final StudentService studentService;
    private final TranscriptService transcriptService;

    public StudentController(StudentService studentService, TranscriptService transcriptService) {
        this.studentService = studentService;
        this.transcriptService = transcriptService;
    }

    @GetMapping("/students")
    public List<StudentSummary> list() {
        return studentService.list();
    }

    @GetMapping("/students/{id}/transcript")
    public ResponseEntity<Transcript> transcript(@PathVariable long id) {
        return ResponseEntity.ok(transcriptService.build(id)
                .orElseThrow(() -> ApiException.notFound("Étudiant introuvable")));
    }
}
