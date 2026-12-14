package hei.school.application;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Port: how the application reads students and their transcript. */
public interface StudentRepository {

    List<Map<String, Object>> findAll();

    Optional<Map<String, Object>> findById(long id);

    boolean existsById(long id);

    /** One row per exercise, with the student's submission and start when they exist. */
    List<Map<String, Object>> findTranscriptRows(long studentId);
}
