package hei.school.infrastructure;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import hei.school.application.StudentRepository;

/** Adapter: PostgreSQL through JDBC. The only place that queries the student tables. */
@Repository
public class JdbcStudentRepository implements StudentRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcStudentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Map<String, Object>> findAll() {
        return jdbcTemplate.queryForList(
                "SELECT id, reference, full_name, email, phone, cohort FROM student ORDER BY full_name");
    }

    @Override
    public Optional<Map<String, Object>> findById(long id) {
        return jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public boolean existsById(long id) {
        return !jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", id).isEmpty();
    }

    @Override
    public List<Map<String, Object>> findTranscriptRows(long studentId) {
        return jdbcTemplate.queryForList(
                "SELECT e.title, e.deadline, e.duration_minutes, e.max_points, s.id AS submission_id, s.submitted_at, s.raw_points, s.feedback, es.started_at "
                        + "FROM exercise e LEFT JOIN submission s ON s.exercise_id = e.id AND s.student_id = ? "
                        + "LEFT JOIN exercise_start es ON es.exercise_id = e.id AND es.student_id = ? "
                        + "ORDER BY e.deadline",
                studentId, studentId);
    }
}
