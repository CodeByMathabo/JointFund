package com.mathabo.jointfund.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.OptionalLong;

import com.mathabo.jointfund.dao.DatabaseConnection;
import com.mathabo.jointfund.dao.GroupDao;
import com.mathabo.jointfund.dao.TransactionDao;
import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;
import com.mathabo.jointfund.model.Transaction;

public final class FundService {
    private final DatabaseConnection databaseConnection;
    private final GroupDao groupDao = new GroupDao();
    private final TransactionDao transactionDao = new TransactionDao();
    private final LedgerVerifier ledgerVerifier = new LedgerVerifier();

    public FundService(DatabaseConnection databaseConnection) {
        this.databaseConnection = Objects.requireNonNull(databaseConnection, "databaseConnection");
    }

    public SavingsGroup createGroup(String groupName, BigDecimal contributionAmount, String penaltyType,
                                    BigDecimal penaltyRate) throws SQLException {
        Objects.requireNonNull(groupName, "groupName");
        Objects.requireNonNull(contributionAmount, "contributionAmount");
        Objects.requireNonNull(penaltyType, "penaltyType");
        Objects.requireNonNull(penaltyRate, "penaltyRate");

        String cleanName = groupName.trim();
        String cleanPenaltyType = penaltyType.trim().toUpperCase(Locale.ROOT);
        if (cleanName.isEmpty()) {
            throw new IllegalArgumentException("A savings group name is required.");
        }
        if (contributionAmount.signum() <= 0) {
            throw new IllegalArgumentException("The contribution amount must be greater than zero.");
        }
        if (!cleanPenaltyType.equals("FLAT") && !cleanPenaltyType.equals("PERCENT")) {
            throw new IllegalArgumentException("Penalty type must be FLAT or PERCENT.");
        }
        if (penaltyRate.signum() < 0) {
            throw new IllegalArgumentException("Penalty rate cannot be negative.");
        }

        try (Connection connection = databaseConnection.open()) {
            SavingsGroup group = new SavingsGroup(0, cleanName, contributionAmount,
                    cleanPenaltyType, penaltyRate);
            return groupDao.createGroup(connection, group);
        }
    }

    public Member addMember(long groupId, String memberName, int turnOrder) throws SQLException {
        Objects.requireNonNull(memberName, "memberName");
        String cleanName = memberName.trim();
        if (cleanName.isEmpty()) {
            throw new IllegalArgumentException("A member name is required.");
        }
        if (turnOrder <= 0) {
            throw new IllegalArgumentException("Payout order must be greater than zero.");
        }

        try (Connection connection = databaseConnection.open()) {
            requireGroup(connection, groupId);
            List<Member> members = groupDao.findMembersByGroup(connection, groupId);
            for (Member member : members) {
                if (member.hasBeenPaidOut()) {
                    throw new IllegalStateException("Finish the current payout cycle before adding a member.");
                }
                if (member.getTurnOrder() == turnOrder) {
                    throw new IllegalArgumentException("That payout order is already in use.");
                }
            }

            return groupDao.addMember(connection,
                    new Member(0, groupId, cleanName, turnOrder, false));
        }
    }

    public List<SavingsGroup> getGroups() throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            return groupDao.findAllGroups(connection);
        }
    }

    public List<Member> getMembersByGroup(long groupId) throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            requireGroup(connection, groupId);
            return groupDao.findMembersByGroup(connection, groupId);
        }
    }

    public List<Transaction> getTransactionsByGroup(long groupId) throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            requireGroup(connection, groupId);
            return findVerifiedTransactions(connection, groupId);
        }
    }

    public Transaction recordDeposit(long groupId, long memberId, BigDecimal amount) throws SQLException {
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("A deposit must be greater than zero.");
        }

        try (Connection connection = databaseConnection.open()) {
            connection.setAutoCommit(false);

            try {
                SavingsGroup group = requireGroup(connection, groupId);
                if (amount.compareTo(group.getContributionAmount()) != 0) {
                    throw new IllegalArgumentException("A deposit must match the group's contribution amount.");
                }

                requireMemberBelongsToGroup(connection, groupId, memberId);
                List<Transaction> transactions = findVerifiedTransactions(connection, groupId);
                requireOpenCycle(connection, groupId);
                Transaction deposit = appendTransaction(connection, transactions, groupId, memberId,
                        Transaction.TransactionType.DEPOSIT, amount);
                connection.commit();
                return deposit;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public Transaction recordPenalty(long groupId, long memberId) throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            connection.setAutoCommit(false);

            try {
                SavingsGroup group = requireGroup(connection, groupId);
                requirePositiveContribution(group);
                requireMemberBelongsToGroup(connection, groupId, memberId);
                List<Transaction> transactions = findVerifiedTransactions(connection, groupId);
                requireOpenCycle(connection, groupId);

                PenaltyRule penaltyRule = createPenaltyRule(group.getPenaltyType());
                BigDecimal penaltyAmount = penaltyRule.calculatePenalty(
                        group.getContributionAmount(), group.getPenaltyRate());
                Transaction penalty = appendTransaction(connection, transactions, groupId, memberId,
                        Transaction.TransactionType.PENALTY, penaltyAmount);
                connection.commit();
                return penalty;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public Transaction payNextMember(long groupId) throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            connection.setAutoCommit(false);

            try {
                requireGroup(connection, groupId);
                List<Transaction> transactions = findVerifiedTransactions(connection, groupId);
                Member nextMember = findNextUnpaidMember(connection, groupId);

                BigDecimal availableBalance = calculateAvailableBalance(transactions);
                if (availableBalance.signum() <= 0) {
                    throw new InsufficientGroupFundsException();
                }

                Transaction payout = appendTransaction(connection, transactions, groupId,
                        nextMember.getMemberId(), Transaction.TransactionType.PAYOUT, availableBalance);
                groupDao.setPaidOut(connection, nextMember.getMemberId(), true);
                connection.commit();
                return payout;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public void startNextCycle(long groupId) throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            connection.setAutoCommit(false);

            try {
                requireGroup(connection, groupId);
                findVerifiedTransactions(connection, groupId);
                List<Member> members = groupDao.findMembersByGroup(connection, groupId);
                if (members.isEmpty()) {
                    throw new CycleNotCompleteException();
                }

                for (Member member : members) {
                    if (!member.hasBeenPaidOut()) {
                        throw new CycleNotCompleteException();
                    }
                }

                for (Member member : members) {
                    groupDao.setPaidOut(connection, member.getMemberId(), false);
                }

                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public BigDecimal getAvailableBalance(long groupId) throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            requireGroup(connection, groupId);
            List<Transaction> transactions = findVerifiedTransactions(connection, groupId);
            return calculateAvailableBalance(transactions);
        }
    }

    public void verifyLedger(long groupId) throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            requireGroup(connection, groupId);
            findVerifiedTransactions(connection, groupId);
        }
    }

    private List<Transaction> findVerifiedTransactions(Connection connection, long groupId)
            throws SQLException {
        List<Transaction> transactions = transactionDao.findByGroup(connection, groupId);
        OptionalLong invalidTransactionId = ledgerVerifier.findFirstInvalidTransactionId(transactions);

        if (invalidTransactionId.isPresent()) {
            throw new LedgerTamperedException(invalidTransactionId.getAsLong());
        }

        return transactions;
    }

    private Transaction appendTransaction(Connection connection, List<Transaction> transactions,
                                          long groupId, long memberId,
                                          Transaction.TransactionType transactionType, BigDecimal amount)
            throws SQLException {
        String previousHash = LedgerVerifier.GENESIS_HASH;
        if (!transactions.isEmpty()) {
            previousHash = transactions.get(transactions.size() - 1).getCurrentHash();
        }

        // The database assigns the ID during insertion, so calculate the hash afterward.
        Transaction pendingTransaction = new Transaction(0, groupId, memberId, transactionType, amount,
                LocalDateTime.now(), previousHash, "");
        Transaction savedTransaction = transactionDao.createTransaction(connection, pendingTransaction);
        String currentHash = ledgerVerifier.calculateHash(savedTransaction);
        transactionDao.updateCurrentHash(connection, savedTransaction.getTransactionId(), currentHash);

        return new Transaction(savedTransaction.getTransactionId(), groupId, memberId, transactionType,
                amount, savedTransaction.getTransactionDate(), previousHash, currentHash);
    }

    private SavingsGroup requireGroup(Connection connection, long groupId) throws SQLException {
        return groupDao.findGroupById(connection, groupId)
                .orElseThrow(() -> new IllegalArgumentException("Savings group was not found."));
    }

    private void requireMemberBelongsToGroup(Connection connection, long groupId, long memberId)
            throws SQLException {
        for (Member member : groupDao.findMembersByGroup(connection, groupId)) {
            if (member.getMemberId() == memberId) {
                return;
            }
        }

        throw new IllegalArgumentException("Member was not found in the savings group.");
    }

    private Member findNextUnpaidMember(Connection connection, long groupId) throws SQLException {
        for (Member member : groupDao.findMembersByGroup(connection, groupId)) {
            if (!member.hasBeenPaidOut()) {
                return member;
            }
        }

        throw new NoEligibleMemberException();
    }

    private void requireOpenCycle(Connection connection, long groupId) throws SQLException {
        List<Member> members = groupDao.findMembersByGroup(connection, groupId);
        if (members.isEmpty()) {
            return;
        }

        for (Member member : members) {
            if (!member.hasBeenPaidOut()) {
                return;
            }
        }

        throw new CycleCompleteException();
    }

    private static PenaltyRule createPenaltyRule(String penaltyType) {
        if ("FLAT".equals(penaltyType)) {
            return new FlatPenalty();
        }
        if ("PERCENT".equals(penaltyType)) {
            return new PercentPenalty();
        }

        throw new IllegalStateException("The savings group has an unsupported penalty type.");
    }

    private static void requirePositiveContribution(SavingsGroup group) {
        if (group.getContributionAmount().signum() <= 0) {
            throw new IllegalStateException("The group's contribution amount must be greater than zero.");
        }
    }

    private static BigDecimal calculateAvailableBalance(List<Transaction> transactions) {
        BigDecimal balance = BigDecimal.ZERO;

        for (Transaction transaction : transactions) {
            if (transaction.getTransactionType() == Transaction.TransactionType.PAYOUT) {
                balance = balance.subtract(transaction.getAmount());
            } else {
                balance = balance.add(transaction.getAmount());
            }
        }

        return balance;
    }

    private static void rollback(Connection connection, Exception originalException) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            originalException.addSuppressed(rollbackException);
        }
    }
}
