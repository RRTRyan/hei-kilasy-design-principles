package hei.school.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One exercise in a transcript. Fields that do not apply are omitted.
 */
public record TranscriptLine(String exercise, LocalDate deadline,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer durationMinutes, String status,
        BigDecimal grade,
        @JsonInclude(JsonInclude.Include.NON_NULL) LocalDateTime submittedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean late,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long timeUsedMinutes,
        @JsonInclude(JsonInclude.Include.NON_NULL) String feedback) {
}
