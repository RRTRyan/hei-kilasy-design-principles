package hei.school;

/**
 * Body of PUT /submissions/{id}/grade.
 */
public record GradeSubmissionRequest(Double points, String feedback) {
}
