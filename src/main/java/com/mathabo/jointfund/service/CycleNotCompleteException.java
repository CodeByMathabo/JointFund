package com.mathabo.jointfund.service;

public final class CycleNotCompleteException extends IllegalStateException {
    public CycleNotCompleteException() {
        super("A new cycle can start only after every member has received a payout.");
    }
}
