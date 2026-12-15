package hei.school;

import java.time.LocalDateTime;

public record StartResponse(long exerciseId, long studentId, LocalDateTime startedAt, int durationMinutes,
        LocalDateTime endsAt) {
}
