package com.mathabo.jointfund.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class FlatPenalty implements PenaltyRule {
    @Override
    public BigDecimal calculatePenalty(BigDecimal contributionAmount, BigDecimal penaltyRate) {
        Objects.requireNonNull(contributionAmount, "contributionAmount");
        Objects.requireNonNull(penaltyRate, "penaltyRate");

        if (penaltyRate.signum() < 0) {
            throw new IllegalArgumentException("Penalty rate cannot be negative.");
        }

        return penaltyRate.setScale(2, RoundingMode.HALF_UP);
    }
}
