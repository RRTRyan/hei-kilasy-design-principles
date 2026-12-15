package hei.school.service;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One student as listed by GET /students. Keeps the database column names.
 */
public record StudentSummary(long id, String reference,
        @JsonProperty("full_name") String fullName, String email, String phone, String cohort) {
}
