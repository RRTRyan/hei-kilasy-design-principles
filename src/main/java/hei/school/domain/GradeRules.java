package hei.school.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Business rules for grading: the only place where a grade is computed.
 * Pure Java: no Spring, no SQL, so it can be tested alone.
 */
public final class GradeRules {

    private static final BigDecimal GRADE_SCALE = new BigDecimal("20");
    private static final LatePenaltyPolicy STANDARD_POLICY = new StandardPenaltyPolicy();

    private GradeRules() {
    }

    /** The standard penalty: -10 % per started day of delay, capped at -50 %. */
    public static BigDecimal penaltyRate(long daysLate) {
        return STANDARD_POLICY.penaltyRate(daysLate);
    }

    /** Grade out of 20 after the late penalty, rounded once (half up) to one decimal. */
    public static BigDecimal penalizedGrade(BigDecimal rawPoints, BigDecimal maxPoints,
                                            SubmissionWindow window, LocalDateTime submittedAt) {
        return penalizedGrade(rawPoints, maxPoints, window, submittedAt, STANDARD_POLICY);
    }

    /** Same, with an explicit policy, so a different rule changes a bean and nothing else. */
    public static BigDecimal penalizedGrade(BigDecimal rawPoints, BigDecimal maxPoints,
                                            SubmissionWindow window, LocalDateTime submittedAt,
                                            LatePenaltyPolicy policy) {
        BigDecimal kept = BigDecimal.ONE.subtract(policy.penaltyRate(window.daysLate(submittedAt)));
        return rawPoints.multiply(GRADE_SCALE).multiply(kept).divide(maxPoints, 1, RoundingMode.HALF_UP);
    }
}
