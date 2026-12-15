package hei.school;

import java.time.LocalDate;

public record ExerciseCreatedResponse(long id, String title, double maxPoints, LocalDate deadline,
        Integer durationMinutes) {
}
