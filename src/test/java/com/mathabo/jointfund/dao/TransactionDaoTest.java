package com.mathabo.jointfund.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;
import com.mathabo.jointfund.model.Transaction;

class TransactionDaoTest {
    @Test
    void savesAndReadsTransactionsInLedgerOrder() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            GroupDao groupDao = new GroupDao();
            TransactionDao transactionDao = new TransactionDao();
            SavingsGroup group = groupDao.createGroup(connection,
                    new SavingsGroup(0, "Saturday Savings", new BigDecimal("250.00"), "FLAT",
                            new BigDecimal("10.00")));
            Member member = groupDao.addMember(connection,
                    new Member(0, group.getGroupId(), "Amina", 1, false));
            String firstHash = "a".repeat(64);
            String secondHash = "b".repeat(64);

            Transaction first = transactionDao.createTransaction(connection,
                    new Transaction(0, group.getGroupId(), member.getMemberId(),
                            Transaction.TransactionType.DEPOSIT, new BigDecimal("250.00"),
                            LocalDateTime.parse("2026-12-05T10:00:00"), "0".repeat(64), firstHash));
            transactionDao.createTransaction(connection,
                    new Transaction(0, group.getGroupId(), member.getMemberId(),
                            Transaction.TransactionType.PENALTY, new BigDecimal("10.00"),
                            LocalDateTime.parse("2026-12-05T11:00:00"), firstHash, secondHash));

            List<Transaction> transactions = transactionDao.findByGroup(connection, group.getGroupId());

            assertEquals(2, transactions.size());
            assertEquals(first.getTransactionId(), transactions.get(0).getTransactionId());
            assertEquals(new BigDecimal("250.00"), transactions.get(0).getAmount());
            assertEquals(LocalDateTime.parse("2026-12-05T10:00:00"),
                    transactions.get(0).getTransactionDate());
            assertEquals(Transaction.TransactionType.PENALTY, transactions.get(1).getTransactionType());
            assertEquals(firstHash, transactions.get(1).getPreviousHash());
        }
    }

    @Test
    void rejectsTransactionsThatUseAnotherGroupsMember() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            GroupDao groupDao = new GroupDao();
            TransactionDao transactionDao = new TransactionDao();
            SavingsGroup firstGroup = groupDao.createGroup(connection,
                    new SavingsGroup(0, "First Group", new BigDecimal("250.00"), "FLAT",
                            new BigDecimal("10.00")));
            SavingsGroup secondGroup = groupDao.createGroup(connection,
                    new SavingsGroup(0, "Second Group", new BigDecimal("300.00"), "PERCENT",
                            new BigDecimal("5.00")));
            Member member = groupDao.addMember(connection,
                    new Member(0, firstGroup.getGroupId(), "Amina", 1, false));

            assertThrows(SQLException.class, () ->
                    transactionDao.createTransaction(connection,
                            new Transaction(0, secondGroup.getGroupId(), member.getMemberId(),
                                    Transaction.TransactionType.DEPOSIT, new BigDecimal("250.00"),
                                    LocalDateTime.parse("2026-12-05T10:00:00"),
                                    "0".repeat(64), "a".repeat(64))));
        }
    }

    private static Connection openInitializedConnection() throws SQLException {
        Connection connection = new DatabaseConnection("jdbc:sqlite::memory:").open();
        DatabaseSchema.initialize(connection);
        return connection;
    }
}
