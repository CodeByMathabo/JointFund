package com.mathabo.jointfund.service;

public final class CycleCompleteException extends IllegalStateException {
    public CycleCompleteException() {
        super("Start the next payout cycle before recording more transactions.");
    }
}
