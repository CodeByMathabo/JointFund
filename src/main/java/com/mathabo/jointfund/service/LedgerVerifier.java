package com.mathabo.jointfund.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;

import com.mathabo.jointfund.model.Transaction;

public final class LedgerVerifier {
    public static final String GENESIS_HASH = "0".repeat(64);
    private static final String HEX_DIGITS = "0123456789abcdef";

    public String calculateHash(Transaction transaction) {
        String values = String.join("|",
                Long.toString(transaction.getTransactionId()),
                Long.toString(transaction.getGroupId()),
                Long.toString(transaction.getMemberId()),
                transaction.getTransactionType().name(),
                transaction.getAmount().toPlainString(),
                transaction.getTransactionDate().toString(),
                transaction.getPreviousHash());

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return toHex(digest.digest(values.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    public OptionalLong findFirstInvalidTransactionId(List<Transaction> transactions) {
        List<Transaction> orderedTransactions = new ArrayList<>(transactions);
        orderedTransactions.sort(Comparator.comparingLong(Transaction::getTransactionId));

        String expectedPreviousHash = GENESIS_HASH;

        for (Transaction transaction : orderedTransactions) {
            if (!expectedPreviousHash.equals(transaction.getPreviousHash())
                    || !calculateHash(transaction).equals(transaction.getCurrentHash())) {
                return OptionalLong.of(transaction.getTransactionId());
            }

            expectedPreviousHash = transaction.getCurrentHash();
        }

        return OptionalLong.empty();
    }

    private static String toHex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);

        for (byte value : bytes) {
            int unsignedValue = value & 0xff;
            result.append(HEX_DIGITS.charAt(unsignedValue >>> 4));
            result.append(HEX_DIGITS.charAt(unsignedValue & 0x0f));
        }

        return result.toString();
    }
}
