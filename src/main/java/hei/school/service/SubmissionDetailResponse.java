package hei.school.service;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A submission as the student or teacher reads it. Grade fields appear only once graded.
 */
public record SubmissionDetailResponse(long id, String exercise, long studentId, String content, String repoUrl,
        LocalDateTime submittedAt, boolean late,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double rawPoints,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double grade,
        @JsonInclude(JsonInclude.Include.NON_NULL) String feedback) {
}
