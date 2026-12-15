package hei.school;

import java.time.LocalDateTime;

public record SubmissionCreatedResponse(long id, LocalDateTime submittedAt, boolean late, String message) {
}
