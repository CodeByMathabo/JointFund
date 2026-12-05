package com.mathabo.jointfund.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class PercentPenalty implements PenaltyRule {
    @Override
    public BigDecimal calculatePenalty(BigDecimal contributionAmount, BigDecimal penaltyRate) {
        Objects.requireNonNull(contributionAmount, "contributionAmount");
        Objects.requireNonNull(penaltyRate, "penaltyRate");

        if (contributionAmount.signum() < 0) {
            throw new IllegalArgumentException("Contribution amount cannot be negative.");
        }
        if (penaltyRate.signum() < 0) {
            throw new IllegalArgumentException("Penalty rate cannot be negative.");
        }

        // Divide by 100 because the rate is entered as a percentage.
        return contributionAmount.multiply(penaltyRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
