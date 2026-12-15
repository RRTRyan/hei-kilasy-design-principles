package hei.school.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import hei.school.domain.Transcript;
import hei.school.domain.TranscriptLine;
import hei.school.domain.GradeRules;
import hei.school.domain.LatePenaltyPolicy;
import hei.school.domain.SubmissionWindow;
import hei.school.repository.StudentRepository;
import hei.school.repository.SubmissionWindowMapper;

/** Grade transcript of a student. */
@Service
public class TranscriptService {

    private final StudentRepository studentRepository;
    private final LatePenaltyPolicy penaltyPolicy;
    private final Clock clock;

    public TranscriptService(StudentRepository studentRepository, LatePenaltyPolicy penaltyPolicy, Clock clock) {
        this.studentRepository = studentRepository;
        this.penaltyPolicy = penaltyPolicy;
        this.clock = clock;
    }

    public Optional<Transcript> build(long studentId) {
        Optional<Map<String, Object>> found = studentRepository.findById(studentId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> student = found.get();

        List<Map<String, Object>> rows = studentRepository.findTranscriptRows(studentId);

        List<TranscriptLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int graded = 0;
        for (Map<String, Object> row : rows) {
            SubmissionWindow window = SubmissionWindowMapper.fromRow(row);
            LocalDateTime submittedAt = null;
            Boolean late = null;
            Long timeUsedMinutes = null;
            String status;
            BigDecimal grade = null;
            String feedback = null;

            if (row.get("submission_id") == null) {
                status = window.hasDeadline() && window.deadline().isBefore(LocalDate.now(clock))
                        ? "NON RENDU"
                        : "À RENDRE";
            } else {
                submittedAt = ((Timestamp) row.get("submitted_at")).toLocalDateTime();
                late = window.isLate(submittedAt);
                if (window.isTimed() && row.get("started_at") != null) {
                    LocalDateTime startedAt = ((Timestamp) row.get("started_at")).toLocalDateTime();
                    timeUsedMinutes = Duration.between(startedAt, submittedAt).toMinutes();
                }
                if (row.get("raw_points") == null) {
                    status = "EN ATTENTE DE CORRECTION";
                } else {
                    BigDecimal raw = (BigDecimal) row.get("raw_points");
                    BigDecimal max = (BigDecimal) row.get("max_points");
                    grade = GradeRules.penalizedGrade(raw, max, window, submittedAt, penaltyPolicy);
                    feedback = (String) row.get("feedback");
                    status = "CORRIGÉ";
                    total = total.add(grade);
                    graded++;
                }
            }
            lines.add(new TranscriptLine((String) row.get("title"), window.deadline(),
                    window.isTimed() ? window.durationMinutes() : null, status, grade,
                    submittedAt, late, timeUsedMinutes, feedback));
        }

        return Optional.of(new Transcript(
                (String) student.get("reference"),
                (String) student.get("full_name"),
                (String) student.get("email"),
                (String) student.get("cohort"),
                lines,
                graded == 0 ? null : total.divide(new BigDecimal(graded), 2, RoundingMode.HALF_UP)));
    }
}
