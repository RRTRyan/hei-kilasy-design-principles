package hei.school.web;

import java.time.LocalDate;

public record ExerciseCreatedResponse(long id, String title, double maxPoints, LocalDate deadline,
        Integer durationMinutes) {
}
