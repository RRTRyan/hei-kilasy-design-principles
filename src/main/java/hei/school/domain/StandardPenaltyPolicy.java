package hei.school.domain;

import java.math.BigDecimal;

/** 10% per started day of delay, capped at 50%. */
public final class StandardPenaltyPolicy implements LatePenaltyPolicy {

    private static final BigDecimal PENALTY_PER_DAY = new BigDecimal("0.10");
    private static final BigDecimal MAX_PENALTY = new BigDecimal("0.50");

    @Override
    public BigDecimal penaltyRate(long daysLate) {
        return PENALTY_PER_DAY.multiply(BigDecimal.valueOf(daysLate)).min(MAX_PENALTY);
    }
}
