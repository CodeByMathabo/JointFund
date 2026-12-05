package com.mathabo.jointfund.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PenaltyRuleTest {
    @Test
    void flatPenaltyUsesTheConfiguredFee() {
        PenaltyRule rule = new FlatPenalty();

        BigDecimal penalty = rule.calculatePenalty(
                new BigDecimal("250.00"), new BigDecimal("10.00"));

        assertEquals(new BigDecimal("10.00"), penalty);
    }

    @Test
    void percentPenaltyCalculatesAndRoundsToCents() {
        PenaltyRule rule = new PercentPenalty();

        BigDecimal penalty = rule.calculatePenalty(
                new BigDecimal("10.10"), new BigDecimal("5.00"));

        assertEquals(new BigDecimal("0.51"), penalty);
    }

    @Test
    void percentPenaltyRejectsNegativeRates() {
        PenaltyRule rule = new PercentPenalty();

        assertThrows(IllegalArgumentException.class, () ->
                rule.calculatePenalty(new BigDecimal("250.00"), new BigDecimal("-5.00")));
    }
}
