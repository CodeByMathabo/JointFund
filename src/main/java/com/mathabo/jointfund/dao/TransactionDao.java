package com.mathabo.jointfund.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.mathabo.jointfund.model.Transaction;

public final class TransactionDao {
    // The ledger adds and reads transactions without editing old entries.
    public Transaction createTransaction(Connection connection, Transaction transaction) throws SQLException {
        String sql = """
                INSERT INTO transactions (
                    group_id, member_id, tx_type, amount, tx_date, previous_hash, current_hash
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, transaction.getGroupId());
            statement.setLong(2, transaction.getMemberId());
            statement.setString(3, transaction.getTransactionType().name());
            statement.setString(4, transaction.getAmount().toPlainString());
            statement.setString(5, transaction.getTransactionDate().toString());
            statement.setString(6, transaction.getPreviousHash());
            statement.setString(7, transaction.getCurrentHash());
            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new SQLException("Creating a transaction did not return an ID.");
                }

                return new Transaction(
                        generatedKeys.getLong(1),
                        transaction.getGroupId(),
                        transaction.getMemberId(),
                        transaction.getTransactionType(),
                        transaction.getAmount(),
                        transaction.getTransactionDate(),
                        transaction.getPreviousHash(),
                        transaction.getCurrentHash());
            }
        }
    }

    public void updateCurrentHash(Connection connection, long transactionId, String currentHash)
            throws SQLException {
        String sql = """
                UPDATE transactions
                SET current_hash = ?
                WHERE tx_id = ? AND current_hash = ''
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, currentHash);
            statement.setLong(2, transactionId);

            if (statement.executeUpdate() != 1) {
                throw new SQLException("Could not complete the new transaction's hash.");
            }
        }
    }

    public List<Transaction> findByGroup(Connection connection, long groupId) throws SQLException {
        String sql = """
                SELECT tx_id, group_id, member_id, tx_type, amount, tx_date, previous_hash, current_hash
                FROM transactions
                WHERE group_id = ?
                ORDER BY tx_id
                """;
        List<Transaction> transactions = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, groupId);

            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    transactions.add(readTransaction(results));
                }
            }
        }

        return transactions;
    }

    private static Transaction readTransaction(ResultSet results) throws SQLException {
        try {
            return new Transaction(
                    results.getLong("tx_id"),
                    results.getLong("group_id"),
                    results.getLong("member_id"),
                    Transaction.TransactionType.valueOf(results.getString("tx_type")),
                    new BigDecimal(results.getString("amount")),
                    LocalDateTime.parse(results.getString("tx_date")),
                    results.getString("previous_hash"),
                    results.getString("current_hash"));
        } catch (IllegalArgumentException | DateTimeException exception) {
            throw new SQLException("A transaction row contains invalid data.", exception);
        }
    }
}
