package com.mathabo.jointfund.service;

public final class InsufficientGroupFundsException extends IllegalStateException {
    public InsufficientGroupFundsException() {
        super("The savings group does not have funds available for a payout.");
    }
}
