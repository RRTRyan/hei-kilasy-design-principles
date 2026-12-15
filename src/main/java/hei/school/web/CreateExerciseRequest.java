package hei.school.web;

/**
 * Body of POST /exercises. The deadline stays a string so the controller can answer a 400.
 */
public record CreateExerciseRequest(String title, String description, Double maxPoints, String deadline,
        Integer durationMinutes, Long teacherId) {
}
