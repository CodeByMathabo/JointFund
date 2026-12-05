package com.mathabo.jointfund.service;

import java.math.BigDecimal;

public interface PenaltyRule {
    BigDecimal calculatePenalty(BigDecimal contributionAmount, BigDecimal penaltyRate);
}
