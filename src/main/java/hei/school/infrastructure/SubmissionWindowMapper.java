package hei.school.infrastructure;

import java.sql.Date;
import java.util.Map;

import hei.school.domain.SubmissionWindow;

/**
 * Builds the submission window of a row selected with deadline and
 * duration_minutes. The only place that reads those two columns from a map.
 */
public final class SubmissionWindowMapper {

    private SubmissionWindowMapper() {
    }

    public static SubmissionWindow fromRow(Map<String, Object> row) {
        Date deadline = (Date) row.get("deadline");
        Integer durationMinutes = (Integer) row.get("duration_minutes");
        return new SubmissionWindow(deadline == null ? null : deadline.toLocalDate(), durationMinutes);
    }
}
