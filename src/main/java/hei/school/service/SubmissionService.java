package hei.school.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hei.school.domain.Exercise;
import hei.school.domain.GradeRules;
import hei.school.domain.LatePenaltyPolicy;
import hei.school.domain.SubmissionWindow;
import hei.school.repository.ExerciseRepository;
import hei.school.repository.StudentRepository;
import hei.school.repository.SubmissionRepository;
import hei.school.repository.SubmissionWindowMapper;

/** Use cases around submissions: submit, read a detail, grade and notify. */
@Service
public class SubmissionService {

    private final ExerciseRepository exerciseRepository;
    private final StudentRepository studentRepository;
    private final SubmissionRepository submissionRepository;
    private final GradeNotifications gradeNotifications;
    private final LatePenaltyPolicy penaltyPolicy;
    private final Clock clock;

    public SubmissionService(ExerciseRepository exerciseRepository, StudentRepository studentRepository,
                             SubmissionRepository submissionRepository, GradeNotifications gradeNotifications,
                             LatePenaltyPolicy penaltyPolicy, Clock clock) {
        this.exerciseRepository = exerciseRepository;
        this.studentRepository = studentRepository;
        this.submissionRepository = submissionRepository;
        this.gradeNotifications = gradeNotifications;
        this.penaltyPolicy = penaltyPolicy;
        this.clock = clock;
    }

    @Transactional
    public SubmitResult submit(long exerciseId, long studentId, String content, String repoUrl) {
        Optional<Exercise> exercise = exerciseRepository.findById(exerciseId);
        if (exercise.isEmpty()) {
            return new SubmitResult.ExerciseNotFound();
        }
        if (!studentRepository.existsById(studentId)) {
            return new SubmitResult.StudentNotFound();
        }
        if (submissionRepository.existsFor(exerciseId, studentId)) {
            return new SubmitResult.AlreadySubmitted();
        }

        SubmissionWindow window = exercise.get().window();
        LocalDateTime now = LocalDateTime.now(clock);
        if (window.isTimed()) {
            Optional<LocalDateTime> startedAt = exerciseRepository.findStart(exerciseId, studentId);
            if (startedAt.isEmpty()) {
                return new SubmitResult.NotStarted();
            }
            if (window.isTimeOver(startedAt.get(), now)) {
                return new SubmitResult.Expired(window.durationMinutes(), startedAt.get());
            }
        }
        boolean late = window.isLate(now);

        long id = submissionRepository.create(exerciseId, studentId, content, repoUrl, now);
        return new SubmitResult.Submitted(id, now, late);
    }

    /** Submission detail, with the grade when the submission is graded. */
    public Optional<SubmissionDetailResponse> findDetail(long id) {
        Optional<Map<String, Object>> found = submissionRepository.findDetailById(id);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> row = found.get();
        SubmissionWindow window = SubmissionWindowMapper.fromRow(row);
        LocalDateTime submittedAt = ((Timestamp) row.get("submitted_at")).toLocalDateTime();

        Double rawPoints = null;
        Double grade = null;
        String feedback = null;
        if (row.get("raw_points") != null) {
            BigDecimal raw = (BigDecimal) row.get("raw_points");
            BigDecimal max = (BigDecimal) row.get("max_points");
            rawPoints = raw.doubleValue();
            grade = GradeRules.penalizedGrade(raw, max, window, submittedAt, penaltyPolicy).doubleValue();
            feedback = (String) row.get("feedback");
        }
        return Optional.of(new SubmissionDetailResponse(
                ((Number) row.get("id")).longValue(),
                (String) row.get("title"),
                ((Number) row.get("student_id")).longValue(),
                (String) row.get("content"),
                (String) row.get("repo_url"),
                submittedAt,
                window.isLate(submittedAt),
                rawPoints,
                grade,
                feedback));
    }

    public GradeResult grade(long id, double points, String feedback) {
        Optional<Map<String, Object>> found = submissionRepository.findGradeContextById(id);
        if (found.isEmpty()) {
            return new GradeResult.SubmissionNotFound();
        }
        Map<String, Object> row = found.get();
        BigDecimal max = (BigDecimal) row.get("max_points");
        double maxPoints = max.doubleValue();
        if (points < 0 || points > maxPoints) {
            return new GradeResult.PointsOutOfRange(max);
        }

        submissionRepository.grade(id, points, feedback);

        SubmissionWindow window = SubmissionWindowMapper.fromRow(row);
        LocalDateTime submittedAt = ((Timestamp) row.get("submitted_at")).toLocalDateTime();
        boolean late = window.isLate(submittedAt);
        double grade = GradeRules.penalizedGrade(BigDecimal.valueOf(points), max, window, submittedAt, penaltyPolicy)
                .doubleValue();

        gradeNotifications.publish(new GradePublished((String) row.get("full_name"), (String) row.get("email"),
                (String) row.get("phone"), (String) row.get("title"), grade, feedback));

        return new GradeResult.Graded(id, points, max, grade, late, feedback);
    }

    public sealed interface SubmitResult
            permits SubmitResult.Submitted, SubmitResult.ExerciseNotFound, SubmitResult.StudentNotFound,
            SubmitResult.AlreadySubmitted, SubmitResult.NotStarted, SubmitResult.Expired {

        record Submitted(long id, LocalDateTime submittedAt, boolean late) implements SubmitResult {
        }

        record ExerciseNotFound() implements SubmitResult {
        }

        record StudentNotFound() implements SubmitResult {
        }

        record AlreadySubmitted() implements SubmitResult {
        }

        record NotStarted() implements SubmitResult {
        }

        record Expired(int durationMinutes, LocalDateTime startedAt) implements SubmitResult {
        }
    }

    public sealed interface GradeResult
            permits GradeResult.Graded, GradeResult.SubmissionNotFound, GradeResult.PointsOutOfRange {

        record Graded(long id, double rawPoints, BigDecimal maxPoints, double grade, boolean late, String feedback)
                implements GradeResult {
        }

        record SubmissionNotFound() implements GradeResult {
        }

        record PointsOutOfRange(BigDecimal maxPoints) implements GradeResult {
        }
    }
}
