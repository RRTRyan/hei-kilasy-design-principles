package hei.school.web;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import hei.school.domain.Transcript;
import hei.school.service.StudentService;
import hei.school.service.StudentSummary;
import hei.school.service.TranscriptService;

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
