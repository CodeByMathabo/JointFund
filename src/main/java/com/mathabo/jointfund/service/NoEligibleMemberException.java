package com.mathabo.jointfund.service;

public final class NoEligibleMemberException extends IllegalStateException {
    public NoEligibleMemberException() {
        super("Every member in this savings group has already received a payout.");
    }
}
