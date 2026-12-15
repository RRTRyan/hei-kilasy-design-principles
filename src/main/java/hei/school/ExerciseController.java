package hei.school;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import hei.school.application.ExerciseService;

@RestController
public class ExerciseController {

    @Autowired
    private ExerciseService exerciseService;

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
    public ResponseEntity<ExerciseCreatedResponse> create(@RequestBody Map<String, Object> body) {
        String title = (String) body.get("title");
        if (title == null || title.trim().isEmpty()) {
            throw ApiException.badRequest("Le titre est obligatoire");
        }
        if (body.get("deadline") == null && body.get("durationMinutes") == null) {
            throw ApiException.badRequest(
                    "Il faut une échéance (format AAAA-MM-JJ), une durée en minutes, ou les deux");
        }
        LocalDate deadline = null;
        if (body.get("deadline") != null) {
            try {
                deadline = LocalDate.parse((String) body.get("deadline"));
            } catch (Exception ex) {
                throw ApiException.badRequest("L'échéance doit être au format AAAA-MM-JJ");
            }
            if (deadline.isBefore(LocalDate.now())) {
                throw ApiException.badRequest("L'échéance doit être dans le futur");
            }
        }
        Integer durationMinutes = null;
        if (body.get("durationMinutes") != null) {
            durationMinutes = ((Number) body.get("durationMinutes")).intValue();
            if (durationMinutes <= 0) {
                throw ApiException.badRequest("La durée doit être positive");
            }
        }
        double maxPoints = 20;
        if (body.get("maxPoints") != null) {
            maxPoints = ((Number) body.get("maxPoints")).doubleValue();
        }
        if (maxPoints <= 0) {
            throw ApiException.badRequest("Le barème doit être positif");
        }
        // TODO: get the logged-in teacher once authentication exists
        long teacherId = 1;
        if (body.get("teacherId") != null) {
            teacherId = ((Number) body.get("teacherId")).longValue();
        }

        long id = exerciseService.create(teacherId, title, (String) body.get("description"), maxPoints,
                deadline, durationMinutes);

        return ResponseEntity.status(201)
                .body(new ExerciseCreatedResponse(id, title, maxPoints, deadline, durationMinutes));
    }

    @PostMapping("/exercises/{id}/start")
    public ResponseEntity<StartResponse> start(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("studentId") == null) {
            throw ApiException.badRequest("studentId est obligatoire");
        }
        long studentId = ((Number) body.get("studentId")).longValue();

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
