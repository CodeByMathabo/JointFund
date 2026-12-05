package com.mathabo.jointfund.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;

class GroupDaoTest {
    @Test
    void savesGroupsAndListsMembersInPayoutOrder() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            GroupDao groupDao = new GroupDao();
            SavingsGroup group = groupDao.createGroup(connection,
                    new SavingsGroup(0, "Saturday Savings", new BigDecimal("250.00"), "FLAT",
                            new BigDecimal("10.00")));
            Member secondMember = groupDao.addMember(connection,
                    new Member(0, group.getGroupId(), "Thabo", 2, false));
            groupDao.addMember(connection, new Member(0, group.getGroupId(), "Thandi", 1, false));

            List<SavingsGroup> groups = groupDao.findAllGroups(connection);
            List<Member> members = groupDao.findMembersByGroup(connection, group.getGroupId());

            assertEquals(1, groups.size());
            assertEquals(new BigDecimal("250.00"), groups.get(0).getContributionAmount());
            assertEquals(new BigDecimal("10.00"), groups.get(0).getPenaltyRate());
            assertEquals("Saturday Savings",
                    groupDao.findGroupById(connection, group.getGroupId()).orElseThrow().getGroupName());
            assertEquals("Thandi", members.get(0).getMemberName());
            assertEquals("Thabo", members.get(1).getMemberName());

            groupDao.setPaidOut(connection, secondMember.getMemberId(), true);

            List<Member> updatedMembers = groupDao.findMembersByGroup(connection, group.getGroupId());
            assertTrue(updatedMembers.get(1).hasBeenPaidOut());
        }
    }

    @Test
    void rejectsMembersForGroupsThatDoNotExist() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            GroupDao groupDao = new GroupDao();

            assertThrows(SQLException.class, () ->
                    groupDao.addMember(connection, new Member(0, 999, "Amina", 1, false)));
        }
    }

    @Test
    void reportsWhenPayoutStatusCannotBeUpdated() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            GroupDao groupDao = new GroupDao();

            assertThrows(SQLException.class, () -> groupDao.setPaidOut(connection, 999, true));
        }
    }

    private static Connection openInitializedConnection() throws SQLException {
        Connection connection = new DatabaseConnection("jdbc:sqlite::memory:").open();
        DatabaseSchema.initialize(connection);
        return connection;
    }
}
