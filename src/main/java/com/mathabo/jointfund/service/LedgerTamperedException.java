package com.mathabo.jointfund.service;

public final class LedgerTamperedException extends IllegalStateException {
    private final long transactionId;

    public LedgerTamperedException(long transactionId) {
        super("Ledger verification failed at transaction " + transactionId + ".");
        this.transactionId = transactionId;
    }

    public long getTransactionId() {
        return transactionId;
    }
}
