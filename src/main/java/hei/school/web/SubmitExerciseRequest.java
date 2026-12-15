package hei.school.web;

/**
 * Body of POST /exercises/{id}/submissions.
 */
public record SubmitExerciseRequest(Long studentId, String content, String repoUrl) {
}
