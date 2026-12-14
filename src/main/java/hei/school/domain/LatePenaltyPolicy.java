package hei.school.domain;

import java.math.BigDecimal;

/** How much of a grade is removed for a number of started days of delay. */
public interface LatePenaltyPolicy {

    BigDecimal penaltyRate(long daysLate);
}
