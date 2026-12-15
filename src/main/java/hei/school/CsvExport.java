package hei.school;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import hei.school.application.GradeExporter;

/**
 * Grades export for the registrar's office (opened in Excel, semicolon separator).
 */
@RestController
public class CsvExport {

    private final GradeExporter gradeExporter;

    public CsvExport(GradeExporter gradeExporter) {
        this.gradeExporter = gradeExporter;
    }

    @GetMapping("/exports/grades.csv")
    public ResponseEntity<String> export() {
        return ResponseEntity.ok()
                .header("Content-Type", gradeExporter.contentType())
                .header("Content-Disposition", "attachment; filename=\"" + gradeExporter.filename() + "\"")
                .body(gradeExporter.export());
    }
}
