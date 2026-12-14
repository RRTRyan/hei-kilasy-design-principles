package hei.school.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Port: how the application reads and writes submissions. */
public interface SubmissionRepository {

    boolean existsFor(long exerciseId, long studentId);

    /** Submission detail with its exercise title, deadline, duration and scale. */
    Optional<Map<String, Object>> findDetailById(long id);

    /** Submission plus the student contact details the grade notification needs. */
    Optional<Map<String, Object>> findGradeContextById(long id);

    /** Every submission, for the registrar's export. */
    List<Map<String, Object>> findAllForExport();

    long create(long exerciseId, long studentId, String content, String repoUrl, LocalDateTime submittedAt);

    void grade(long id, double points, String feedback);
}
