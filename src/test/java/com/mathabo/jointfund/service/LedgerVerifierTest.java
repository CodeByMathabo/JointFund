package com.mathabo.jointfund.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.OptionalLong;

import org.junit.jupiter.api.Test;

import com.mathabo.jointfund.model.Transaction;

class LedgerVerifierTest {
    private final LedgerVerifier verifier = new LedgerVerifier();

    @Test
    void acceptsTransactionsLinkedByTheirHashes() {
        Transaction first = createTransaction(1, LedgerVerifier.GENESIS_HASH, "250.00", "");
        first = withCalculatedHash(first);
        Transaction second = createTransaction(2, first.getCurrentHash(), "10.00", "");
        second = withCalculatedHash(second);

        assertTrue(verifier.findFirstInvalidTransactionId(List.of(second, first)).isEmpty());
    }

    @Test
    void identifiesTheFirstRecordWhoseDataWasChanged() {
        Transaction first = createTransaction(1, LedgerVerifier.GENESIS_HASH, "250.00", "");
        first = withCalculatedHash(first);
        Transaction second = createTransaction(2, first.getCurrentHash(), "10.00", "");
        second = withCalculatedHash(second);
        Transaction changedFirst = createTransaction(1, LedgerVerifier.GENESIS_HASH, "251.00",
                first.getCurrentHash());

        OptionalLong invalidTransactionId =
                verifier.findFirstInvalidTransactionId(List.of(first, changedFirst, second));

        assertEquals(OptionalLong.of(1), invalidTransactionId);
    }

    private static Transaction createTransaction(long transactionId, String previousHash,
                                                 String amount, String currentHash) {
        return new Transaction(transactionId, 1, 1, Transaction.TransactionType.DEPOSIT,
                new BigDecimal(amount), LocalDateTime.parse("2026-12-05T12:00:00"),
                previousHash, currentHash);
    }

    private Transaction withCalculatedHash(Transaction transaction) {
        String hash = verifier.calculateHash(transaction);
        return new Transaction(transaction.getTransactionId(), transaction.getGroupId(),
                transaction.getMemberId(), transaction.getTransactionType(), transaction.getAmount(),
                transaction.getTransactionDate(), transaction.getPreviousHash(), hash);
    }
}
