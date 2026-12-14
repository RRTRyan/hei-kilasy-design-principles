package hei.school.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import hei.school.Exercise;

/** Use cases around exercises: list, find, create and start the countdown. */
@Service
public class ExerciseService {

    private final ExerciseRepository exerciseRepository;
    private final StudentRepository studentRepository;

    public ExerciseService(ExerciseRepository exerciseRepository, StudentRepository studentRepository) {
        this.exerciseRepository = exerciseRepository;
        this.studentRepository = studentRepository;
    }

    public List<Exercise> list() {
        return exerciseRepository.findAll();
    }

    public Optional<Exercise> find(long id) {
        return exerciseRepository.findById(id);
    }

    public long create(long teacherId, String title, String description, double maxPoints,
                       LocalDate deadline, Integer durationMinutes) {
        long id = exerciseRepository.create(teacherId, title, description, maxPoints, deadline, durationMinutes);
        System.out.println("Nouvel exercice créé : " + title + " (id " + id + ")");
        return id;
    }

    public StartResult start(long exerciseId, long studentId) {
        Optional<Exercise> found = exerciseRepository.findById(exerciseId);
        if (found.isEmpty()) {
            return new StartResult.ExerciseNotFound();
        }
        Exercise exercise = found.get();
        if (!exercise.window().isTimed()) {
            return new StartResult.NotTimed();
        }
        if (!studentRepository.existsById(studentId)) {
            return new StartResult.StudentNotFound();
        }
        Optional<LocalDateTime> alreadyStarted = exerciseRepository.findStart(exerciseId, studentId);
        LocalDateTime startedAt = alreadyStarted.orElseGet(LocalDateTime::now);
        if (alreadyStarted.isEmpty()) {
            exerciseRepository.start(exerciseId, studentId, startedAt);
        }
        return new StartResult.Started(startedAt, exercise.window().durationMinutes(), alreadyStarted.isEmpty());
    }

    public sealed interface StartResult
            permits StartResult.Started, StartResult.ExerciseNotFound, StartResult.NotTimed, StartResult.StudentNotFound {

        record Started(LocalDateTime startedAt, int durationMinutes, boolean created) implements StartResult {
        }

        record ExerciseNotFound() implements StartResult {
        }

        record NotTimed() implements StartResult {
        }

        record StudentNotFound() implements StartResult {
        }
    }
}
