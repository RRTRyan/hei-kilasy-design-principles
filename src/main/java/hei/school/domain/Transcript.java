package hei.school.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * One student's transcript. Deadline, grade and average are always sent (null when
 * not applicable); fields that do not apply are omitted.
 */
public record Transcript(String reference, String student, String email, String cohort, List<TranscriptLine> exercises,
        BigDecimal average) {
}
