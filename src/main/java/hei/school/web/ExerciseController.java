package hei.school.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import hei.school.domain.Exercise;
import hei.school.service.ExerciseService;

@RestController
public class ExerciseController {

    private final ExerciseService exerciseService;
    private final Clock clock;

    public ExerciseController(ExerciseService exerciseService, Clock clock) {
        this.exerciseService = exerciseService;
        this.clock = clock;
    }

    @GetMapping("/exercises")
    public List<Exercise> list() {
        return exerciseService.list();
    }

    @GetMapping("/exercises/{id}")
    public ResponseEntity<Exercise> get(@PathVariable long id) {
        return ResponseEntity.ok(exerciseService.find(id)
                .orElseThrow(() -> ApiException.notFound("Exercice introuvable")));
    }

    @PostMapping("/exercises")
    public ResponseEntity<ExerciseCreatedResponse> create(@RequestBody CreateExerciseRequest body) {
        String title = body.title();
        if (title == null || title.trim().isEmpty()) {
            throw ApiException.badRequest("Le titre est obligatoire");
        }
        if (body.deadline() == null && body.durationMinutes() == null) {
            throw ApiException.badRequest(
                    "Il faut une échéance (format AAAA-MM-JJ), une durée en minutes, ou les deux");
        }
        LocalDate deadline = null;
        if (body.deadline() != null) {
            try {
                deadline = LocalDate.parse(body.deadline());
            } catch (Exception ex) {
                throw ApiException.badRequest("L'échéance doit être au format AAAA-MM-JJ");
            }
            if (deadline.isBefore(LocalDate.now(clock))) {
                throw ApiException.badRequest("L'échéance doit être dans le futur");
            }
        }
        Integer durationMinutes = body.durationMinutes();
        if (durationMinutes != null && durationMinutes <= 0) {
            throw ApiException.badRequest("La durée doit être positive");
        }
        double maxPoints = body.maxPoints() == null ? 20 : body.maxPoints();
        if (maxPoints <= 0) {
            throw ApiException.badRequest("Le barème doit être positif");
        }
        // TODO: get the logged-in teacher once authentication exists
        long teacherId = body.teacherId() == null ? 1 : body.teacherId();

        long id = exerciseService.create(teacherId, title, body.description(), maxPoints,
                deadline, durationMinutes);

        return ResponseEntity.status(201)
                .body(new ExerciseCreatedResponse(id, title, maxPoints, deadline, durationMinutes));
    }

    @PostMapping("/exercises/{id}/start")
    public ResponseEntity<StartResponse> start(@PathVariable long id, @RequestBody StartExerciseRequest body) {
        if (body.studentId() == null) {
            throw ApiException.badRequest("studentId est obligatoire");
        }
        long studentId = body.studentId();

        return switch (exerciseService.start(id, studentId)) {
            case ExerciseService.StartResult.Started started -> ResponseEntity
                    .status(started.created() ? 201 : 200)
                    .body(new StartResponse(id, studentId, started.startedAt(), started.durationMinutes(),
                            started.startedAt().plusMinutes(started.durationMinutes())));
            case ExerciseService.StartResult.ExerciseNotFound notFound ->
                    throw ApiException.notFound("Exercice introuvable");
            case ExerciseService.StartResult.NotTimed notTimed ->
                    throw ApiException.badRequest("Cet exercice n'est pas minuté");
            case ExerciseService.StartResult.StudentNotFound notFound ->
                    throw ApiException.notFound("Étudiant introuvable");
        };
    }
}
