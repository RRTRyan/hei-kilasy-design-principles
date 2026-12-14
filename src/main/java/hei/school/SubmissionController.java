package hei.school;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import hei.school.application.SubmissionService;

@RestController
public class SubmissionController {

    @Autowired
    private SubmissionService submissionService;

    @PostMapping("/exercises/{id}/submissions")
    public ResponseEntity<?> submit(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("studentId") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "studentId est obligatoire"));
        }
        long studentId = ((Number) body.get("studentId")).longValue();
        String content = (String) body.get("content");
        String repoUrl = (String) body.get("repoUrl");
        if ((content == null || content.isBlank()) && (repoUrl == null || repoUrl.isBlank())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Il faut du code ou un lien vers un dépôt GitHub"));
        }
        if (repoUrl != null && !repoUrl.isBlank() && !repoUrl.startsWith("https://github.com/")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le lien doit pointer vers GitHub"));
        }

        return switch (submissionService.submit(id, studentId, content, repoUrl)) {
            case SubmissionService.SubmitResult.Submitted submitted -> {
                Map<String, Object> result = new HashMap<>();
                result.put("id", submitted.id());
                result.put("submittedAt", submitted.submittedAt());
                result.put("late", submitted.late());
                result.put("message", submitted.late()
                        ? "Soumission enregistrée, mais en retard"
                        : "Soumission enregistrée");
                yield ResponseEntity.status(201).body(result);
            }
            case SubmissionService.SubmitResult.ExerciseNotFound notFound -> ResponseEntity.status(404)
                    .body(Map.of("error", "Exercice introuvable"));
            case SubmissionService.SubmitResult.StudentNotFound notFound -> ResponseEntity.status(404)
                    .body(Map.of("error", "Étudiant introuvable"));
            case SubmissionService.SubmitResult.AlreadySubmitted already -> ResponseEntity.status(409)
                    .body(Map.of("error", "Cet étudiant a déjà soumis cet exercice"));
            case SubmissionService.SubmitResult.NotStarted notStarted -> ResponseEntity.status(422)
                    .body(Map.of("error", "Cet exercice est minuté : démarrez-le avec POST /exercises/" + id
                            + "/start avant de soumettre"));
            case SubmissionService.SubmitResult.Expired expired -> ResponseEntity.status(422)
                    .body(Map.of("error", "Temps écoulé : l'exercice durait " + expired.durationMinutes()
                            + " minutes et a été démarré à " + expired.startedAt()));
        };
    }

    @GetMapping("/submissions/{id}")
    public ResponseEntity<?> get(@PathVariable long id) {
        Optional<Map<String, Object>> found = submissionService.findDetail(id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Soumission introuvable"));
        }
        return ResponseEntity.ok(found.get());
    }

    @PutMapping("/submissions/{id}/grade")
    public ResponseEntity<?> grade(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("points") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "points est obligatoire"));
        }
        double points = ((Number) body.get("points")).doubleValue();
        String feedback = (String) body.get("feedback");

        return switch (submissionService.grade(id, points, feedback)) {
            case SubmissionService.GradeResult.Graded graded -> {
                Map<String, Object> result = new HashMap<>();
                result.put("id", graded.id());
                result.put("rawPoints", graded.rawPoints());
                result.put("maxPoints", graded.maxPoints().doubleValue());
                result.put("grade", graded.grade());
                result.put("late", graded.late());
                result.put("feedback", graded.feedback());
                yield ResponseEntity.ok(result);
            }
            case SubmissionService.GradeResult.SubmissionNotFound notFound -> ResponseEntity.status(404)
                    .body(Map.of("error", "Soumission introuvable"));
            case SubmissionService.GradeResult.PointsOutOfRange outOfRange -> ResponseEntity.badRequest()
                    .body(Map.of("error", "Les points doivent être entre 0 et "
                            + outOfRange.maxPoints().doubleValue()));
        };
    }
}
