package com.mathabo.jointfund.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.mathabo.jointfund.dao.DatabaseConnection;
import com.mathabo.jointfund.dao.DatabaseSchema;
import com.mathabo.jointfund.dao.GroupDao;
import com.mathabo.jointfund.dao.TransactionDao;
import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;
import com.mathabo.jointfund.model.Transaction;

class FundServiceTest {
    @TempDir
    Path temporaryDirectory;

    private DatabaseConnection databaseConnection;
    private GroupDao groupDao;
    private TransactionDao transactionDao;
    private FundService fundService;
    private SavingsGroup group;
    private Member firstMember;
    private Member secondMember;

    @BeforeEach
    void setUp() throws SQLException {
        databaseConnection = new DatabaseConnection(temporaryDirectory.resolve("jointfund.db"));
        groupDao = new GroupDao();
        transactionDao = new TransactionDao();
        fundService = new FundService(databaseConnection);

        try (Connection connection = databaseConnection.open()) {
            DatabaseSchema.initialize(connection);
            group = groupDao.createGroup(connection,
                    new SavingsGroup(0, "Saturday Savings", new BigDecimal("250.00"), "FLAT",
                            new BigDecimal("10.00")));
            firstMember = groupDao.addMember(connection,
                    new Member(0, group.getGroupId(), "Thandi", 1, false));
            secondMember = groupDao.addMember(connection,
                    new Member(0, group.getGroupId(), "Thabo", 2, false));
        }
    }

    @Test
    void recordsDepositAndPenaltyAndPaysTheFirstMemberFromThePool() throws SQLException {
        Transaction deposit = fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(),
                new BigDecimal("250.0"));
        Transaction penalty = fundService.recordPenalty(group.getGroupId(), secondMember.getMemberId());
        Transaction payout = fundService.payNextMember(group.getGroupId());

        assertEquals(new BigDecimal("250.0"), deposit.getAmount());
        assertEquals(new BigDecimal("10.00"), penalty.getAmount());
        assertEquals(deposit.getCurrentHash(), penalty.getPreviousHash());
        assertEquals(penalty.getCurrentHash(), payout.getPreviousHash());
        assertEquals(firstMember.getMemberId(), payout.getMemberId());
        assertEquals(new BigDecimal("260.00"), payout.getAmount());
        assertEquals(new BigDecimal("0.00"), fundService.getAvailableBalance(group.getGroupId()));
        assertTrue(findMembers().get(0).hasBeenPaidOut());
        assertFalse(findMembers().get(1).hasBeenPaidOut());
        fundService.verifyLedger(group.getGroupId());
    }

    @Test
    void rejectsDepositsThatDoNotMatchTheGroupContribution() throws SQLException {
        assertThrows(IllegalArgumentException.class, () ->
                fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(),
                        new BigDecimal("249.99")));

        assertTrue(findTransactions().isEmpty());
    }

    @Test
    void createsGroupsAndAddsMembersWithValidatedPayoutOrder() throws SQLException {
        SavingsGroup newGroup = fundService.createGroup("  Weekend Savings  ",
                new BigDecimal("300.00"), "percent", new BigDecimal("5.00"));
        Member newMember = fundService.addMember(newGroup.getGroupId(), "  Amina  ", 1);

        assertEquals("Weekend Savings", newGroup.getGroupName());
        assertEquals("PERCENT", newGroup.getPenaltyType());
        assertEquals("Amina", newMember.getMemberName());
        assertThrows(IllegalArgumentException.class, () ->
                fundService.addMember(newGroup.getGroupId(), "Thabo", 1));
        assertEquals(2, fundService.getGroups().size());
    }

    @Test
    void calculatesPercentagePenaltyFromTheConfiguredContribution() throws SQLException {
        SavingsGroup percentageGroup;
        Member member;
        try (Connection connection = databaseConnection.open()) {
            percentageGroup = groupDao.createGroup(connection,
                    new SavingsGroup(0, "Percentage Group", new BigDecimal("250.00"), "PERCENT",
                            new BigDecimal("5.00")));
            member = groupDao.addMember(connection,
                    new Member(0, percentageGroup.getGroupId(), "Amina", 1, false));
        }

        Transaction penalty = fundService.recordPenalty(percentageGroup.getGroupId(), member.getMemberId());

        assertEquals(new BigDecimal("12.50"), penalty.getAmount());
    }

    @Test
    void reportsWhenTheLedgerHasBeenChanged() throws SQLException {
        Transaction deposit = fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(),
                new BigDecimal("250.00"));

        try (Connection connection = databaseConnection.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE transactions SET amount = ? WHERE tx_id = ?")) {
            statement.setString(1, "251.00");
            statement.setLong(2, deposit.getTransactionId());
            statement.executeUpdate();
        }

        LedgerTamperedException exception = assertThrows(LedgerTamperedException.class, () ->
                fundService.recordDeposit(group.getGroupId(), secondMember.getMemberId(),
                        new BigDecimal("250.00")));

        assertEquals(deposit.getTransactionId(), exception.getTransactionId());
        assertEquals(1, findTransactions().size());
    }

    @Test
    void doesNotPayOutWhenTheGroupHasNoAvailableFunds() {
        assertThrows(InsufficientGroupFundsException.class, () ->
                fundService.payNextMember(group.getGroupId()));
    }

    @Test
    void stopsPayoutsAfterEveryMemberHasReceivedOne() throws SQLException {
        fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(), new BigDecimal("250.00"));
        Transaction firstPayout = fundService.payNextMember(group.getGroupId());
        fundService.recordDeposit(group.getGroupId(), secondMember.getMemberId(), new BigDecimal("250.00"));
        Transaction secondPayout = fundService.payNextMember(group.getGroupId());

        assertEquals(firstMember.getMemberId(), firstPayout.getMemberId());
        assertEquals(secondMember.getMemberId(), secondPayout.getMemberId());
        assertThrows(NoEligibleMemberException.class, () ->
                fundService.payNextMember(group.getGroupId()));
    }

    @Test
    void preventsChangingTheMemberOrderAfterPayoutsBegin() throws SQLException {
        fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(), new BigDecimal("250.00"));
        fundService.payNextMember(group.getGroupId());

        assertThrows(IllegalStateException.class, () ->
                fundService.addMember(group.getGroupId(), "Amina", 3));
    }

    @Test
    void startsAnotherCycleOnlyAfterEveryMemberHasBeenPaid() throws SQLException {
        assertThrows(CycleNotCompleteException.class, () ->
                fundService.startNextCycle(group.getGroupId()));

        fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(), new BigDecimal("250.00"));
        fundService.payNextMember(group.getGroupId());
        fundService.recordDeposit(group.getGroupId(), secondMember.getMemberId(), new BigDecimal("250.00"));
        fundService.payNextMember(group.getGroupId());
        assertThrows(CycleCompleteException.class, () ->
                fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(),
                        new BigDecimal("250.00")));
        fundService.startNextCycle(group.getGroupId());

        assertFalse(findMembers().get(0).hasBeenPaidOut());
        assertFalse(findMembers().get(1).hasBeenPaidOut());

        fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(), new BigDecimal("250.00"));
        Transaction nextCyclePayout = fundService.payNextMember(group.getGroupId());
        assertEquals(firstMember.getMemberId(), nextCyclePayout.getMemberId());
    }

    @Test
    void rollsBackPayoutWhenMemberStatusCannotBeUpdated() throws SQLException {
        fundService.recordDeposit(group.getGroupId(), firstMember.getMemberId(), new BigDecimal("250.00"));

        try (Connection connection = databaseConnection.open();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER reject_payout_status
                    BEFORE UPDATE OF paid_out ON members
                    BEGIN
                        SELECT RAISE(ABORT, 'Payout status update rejected');
                    END
                    """);
        }

        assertThrows(SQLException.class, () -> fundService.payNextMember(group.getGroupId()));

        assertEquals(1, findTransactions().size());
        assertFalse(findMembers().get(0).hasBeenPaidOut());
    }

    private List<Transaction> findTransactions() throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            return transactionDao.findByGroup(connection, group.getGroupId());
        }
    }

    private List<Member> findMembers() throws SQLException {
        try (Connection connection = databaseConnection.open()) {
            return groupDao.findMembersByGroup(connection, group.getGroupId());
        }
    }

}
