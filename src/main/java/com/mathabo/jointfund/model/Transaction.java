package com.mathabo.jointfund.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class Transaction {
    public enum TransactionType {
        DEPOSIT,
        PENALTY,
        PAYOUT
    }

    private final long transactionId;
    private final long groupId;
    private final long memberId;
    private final TransactionType transactionType;
    private final BigDecimal amount;
    private final LocalDateTime transactionDate;
    private final String previousHash;
    private final String currentHash;

    public Transaction(long transactionId, long groupId, long memberId, TransactionType transactionType,
                       BigDecimal amount, LocalDateTime transactionDate, String previousHash, String currentHash) {
        this.transactionId = transactionId;
        this.groupId = groupId;
        this.memberId = memberId;
        this.transactionType = transactionType;
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.previousHash = previousHash;
        this.currentHash = currentHash;
    }

    public long getTransactionId() {
        return transactionId;
    }

    public long getGroupId() {
        return groupId;
    }

    public long getMemberId() {
        return memberId;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDateTime getTransactionDate() {
        return transactionDate;
    }

    public String getPreviousHash() {
        return previousHash;
    }

    public String getCurrentHash() {
        return currentHash;
    }
}
