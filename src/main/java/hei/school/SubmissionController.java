package hei.school;

import java.util.Map;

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
    public ResponseEntity<SubmissionCreatedResponse> submit(@PathVariable long id,
            @RequestBody Map<String, Object> body) {
        if (body.get("studentId") == null) {
            throw ApiException.badRequest("studentId est obligatoire");
        }
        long studentId = ((Number) body.get("studentId")).longValue();
        String content = (String) body.get("content");
        String repoUrl = (String) body.get("repoUrl");
        if ((content == null || content.isBlank()) && (repoUrl == null || repoUrl.isBlank())) {
            throw ApiException.badRequest("Il faut du code ou un lien vers un dépôt GitHub");
        }
        if (repoUrl != null && !repoUrl.isBlank() && !repoUrl.startsWith("https://github.com/")) {
            throw ApiException.badRequest("Le lien doit pointer vers GitHub");
        }

        return switch (submissionService.submit(id, studentId, content, repoUrl)) {
            case SubmissionService.SubmitResult.Submitted submitted -> ResponseEntity.status(201)
                    .body(new SubmissionCreatedResponse(submitted.id(), submitted.submittedAt(), submitted.late(),
                            submitted.late()
                                    ? "Soumission enregistrée, mais en retard"
                                    : "Soumission enregistrée"));
            case SubmissionService.SubmitResult.ExerciseNotFound notFound ->
                    throw ApiException.notFound("Exercice introuvable");
            case SubmissionService.SubmitResult.StudentNotFound notFound ->
                    throw ApiException.notFound("Étudiant introuvable");
            case SubmissionService.SubmitResult.AlreadySubmitted already ->
                    throw ApiException.conflict("Cet étudiant a déjà soumis cet exercice");
            case SubmissionService.SubmitResult.NotStarted notStarted -> throw ApiException.unprocessable(
                    "Cet exercice est minuté : démarrez-le avec POST /exercises/" + id + "/start avant de soumettre");
            case SubmissionService.SubmitResult.Expired expired -> throw ApiException.unprocessable(
                    "Temps écoulé : l'exercice durait " + expired.durationMinutes()
                            + " minutes et a été démarré à " + expired.startedAt());
        };
    }

    @GetMapping("/submissions/{id}")
    public ResponseEntity<SubmissionDetailResponse> get(@PathVariable long id) {
        return ResponseEntity.ok(submissionService.findDetail(id)
                .orElseThrow(() -> ApiException.notFound("Soumission introuvable")));
    }

    @PutMapping("/submissions/{id}/grade")
    public ResponseEntity<GradeResponse> grade(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("points") == null) {
            throw ApiException.badRequest("points est obligatoire");
        }
        double points = ((Number) body.get("points")).doubleValue();
        String feedback = (String) body.get("feedback");

        return switch (submissionService.grade(id, points, feedback)) {
            case SubmissionService.GradeResult.Graded graded -> ResponseEntity.ok(
                    new GradeResponse(graded.id(), graded.rawPoints(), graded.maxPoints().doubleValue(),
                            graded.grade(), graded.late(), graded.feedback()));
            case SubmissionService.GradeResult.SubmissionNotFound notFound ->
                    throw ApiException.notFound("Soumission introuvable");
            case SubmissionService.GradeResult.PointsOutOfRange outOfRange ->
                    throw ApiException.badRequest("Les points doivent être entre 0 et "
                            + outOfRange.maxPoints().doubleValue());
        };
    }
}
