package hei.school.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import hei.school.domain.GradeRules;
import hei.school.domain.LatePenaltyPolicy;
import hei.school.domain.SubmissionWindow;
import hei.school.infrastructure.SubmissionWindowMapper;

/** Grade transcript of a student. */
@Service
public class TranscriptService {

    private final StudentRepository studentRepository;
    private final LatePenaltyPolicy penaltyPolicy;

    public TranscriptService(StudentRepository studentRepository, LatePenaltyPolicy penaltyPolicy) {
        this.studentRepository = studentRepository;
        this.penaltyPolicy = penaltyPolicy;
    }

    public Map<String, Object> build(long studentId) {
        Optional<Map<String, Object>> found = studentRepository.findById(studentId);
        if (found.isEmpty()) {
            return null;
        }
        Map<String, Object> student = found.get();

        List<Map<String, Object>> rows = studentRepository.findTranscriptRows(studentId);

        List<Map<String, Object>> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int graded = 0;
        for (Map<String, Object> row : rows) {
            Map<String, Object> line = new LinkedHashMap<>();
            SubmissionWindow window = SubmissionWindowMapper.fromRow(row);
            line.put("exercise", row.get("title"));
            line.put("deadline", window.deadline());
            if (window.isTimed()) {
                line.put("durationMinutes", window.durationMinutes());
            }

            if (row.get("submission_id") == null) {
                if (window.hasDeadline() && window.deadline().isBefore(LocalDate.now())) {
                    line.put("status", "NON RENDU");
                } else {
                    line.put("status", "À RENDRE");
                }
                line.put("grade", null);
            } else {
                LocalDateTime submittedAt = ((Timestamp) row.get("submitted_at")).toLocalDateTime();
                line.put("submittedAt", submittedAt);
                line.put("late", window.isLate(submittedAt));
                if (window.isTimed() && row.get("started_at") != null) {
                    LocalDateTime startedAt = ((Timestamp) row.get("started_at")).toLocalDateTime();
                    line.put("timeUsedMinutes", java.time.Duration.between(startedAt, submittedAt).toMinutes());
                }
                if (row.get("raw_points") == null) {
                    line.put("status", "EN ATTENTE DE CORRECTION");
                    line.put("grade", null);
                } else {
                    BigDecimal raw = (BigDecimal) row.get("raw_points");
                    BigDecimal max = (BigDecimal) row.get("max_points");
                    BigDecimal grade = GradeRules.penalizedGrade(raw, max, window, submittedAt, penaltyPolicy);
                    line.put("status", "CORRIGÉ");
                    line.put("grade", grade);
                    line.put("feedback", row.get("feedback"));
                    total = total.add(grade);
                    graded++;
                }
            }
            lines.add(line);
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reference", student.get("reference"));
        report.put("student", student.get("full_name"));
        report.put("email", student.get("email"));
        report.put("cohort", student.get("cohort"));
        report.put("exercises", lines);
        report.put("average", graded == 0 ? null : total.divide(new BigDecimal(graded), 2, RoundingMode.HALF_UP));
        return report;
    }
}
