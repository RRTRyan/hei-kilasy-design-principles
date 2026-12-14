package hei.school.infrastructure;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import hei.school.application.SubmissionRepository;

/** Adapter: PostgreSQL through JDBC. The only place that reads or writes submissions. */
@Repository
public class JdbcSubmissionRepository implements SubmissionRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcSubmissionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean existsFor(long exerciseId, long studentId) {
        Integer already = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM submission WHERE exercise_id = ? AND student_id = ?",
                Integer.class, exerciseId, studentId);
        return already != null && already > 0;
    }

    @Override
    public Optional<Map<String, Object>> findDetailById(long id) {
        return jdbcTemplate.queryForList(
                "SELECT s.*, e.title, e.deadline, e.duration_minutes, e.max_points FROM submission s JOIN exercise e ON e.id = s.exercise_id WHERE s.id = ?",
                id).stream().findFirst();
    }

    @Override
    public Optional<Map<String, Object>> findGradeContextById(long id) {
        return jdbcTemplate.queryForList(
                "SELECT s.*, e.title, e.deadline, e.duration_minutes, e.max_points, st.full_name, st.email, st.phone "
                        + "FROM submission s JOIN exercise e ON e.id = s.exercise_id JOIN student st ON st.id = s.student_id "
                        + "WHERE s.id = ?",
                id).stream().findFirst();
    }

    @Override
    public List<Map<String, Object>> findAllForExport() {
        return jdbcTemplate.queryForList(
                "SELECT st.reference, st.full_name, st.email, st.cohort, e.title, e.deadline, e.duration_minutes, s.submitted_at, s.raw_points, e.max_points "
                        + "FROM submission s JOIN student st ON st.id = s.student_id JOIN exercise e ON e.id = s.exercise_id "
                        + "ORDER BY st.full_name, e.deadline");
    }

    @Override
    public long create(long exerciseId, long studentId, String content, String repoUrl, LocalDateTime submittedAt) {
        jdbcTemplate.update(
                "INSERT INTO submission (exercise_id, student_id, content, repo_url, submitted_at) VALUES (?, ?, ?, ?, ?)",
                exerciseId, studentId, content, repoUrl, Timestamp.valueOf(submittedAt));
        return jdbcTemplate.queryForObject("SELECT max(id) FROM submission", Long.class);
    }

    @Override
    public void grade(long id, double points, String feedback) {
        jdbcTemplate.update("UPDATE submission SET raw_points = ?, feedback = ?, graded_at = now() WHERE id = ?",
                points, feedback, id);
    }
}
