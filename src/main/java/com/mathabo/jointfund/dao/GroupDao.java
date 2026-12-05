package com.mathabo.jointfund.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;

public final class GroupDao {
    public SavingsGroup createGroup(Connection connection, SavingsGroup group) throws SQLException {
        String sql = """
                INSERT INTO savings_groups (group_name, contribution_amount, penalty_type, penalty_rate)
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, group.getGroupName());
            statement.setString(2, group.getContributionAmount().toPlainString());
            statement.setString(3, group.getPenaltyType());
            statement.setString(4, group.getPenaltyRate().toPlainString());
            statement.executeUpdate();

            long groupId = readGeneratedId(statement, "savings group");
            return new SavingsGroup(groupId, group.getGroupName(), group.getContributionAmount(),
                    group.getPenaltyType(), group.getPenaltyRate());
        }
    }

    public Member addMember(Connection connection, Member member) throws SQLException {
        String sql = """
                INSERT INTO members (group_id, member_name, turn_order, paid_out)
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, member.getGroupId());
            statement.setString(2, member.getMemberName());
            statement.setInt(3, member.getTurnOrder());
            statement.setInt(4, member.hasBeenPaidOut() ? 1 : 0);
            statement.executeUpdate();

            long memberId = readGeneratedId(statement, "member");
            return new Member(memberId, member.getGroupId(), member.getMemberName(), member.getTurnOrder(),
                    member.hasBeenPaidOut());
        }
    }

    public List<SavingsGroup> findAllGroups(Connection connection) throws SQLException {
        String sql = """
                SELECT group_id, group_name, contribution_amount, penalty_type, penalty_rate
                FROM savings_groups
                ORDER BY group_id
                """;
        List<SavingsGroup> groups = new ArrayList<>();

        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(sql)) {
            while (results.next()) {
                groups.add(readGroup(results));
            }
        }

        return groups;
    }

    public Optional<SavingsGroup> findGroupById(Connection connection, long groupId) throws SQLException {
        String sql = """
                SELECT group_id, group_name, contribution_amount, penalty_type, penalty_rate
                FROM savings_groups
                WHERE group_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, groupId);

            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }

                return Optional.of(readGroup(results));
            }
        }
    }

    public List<Member> findMembersByGroup(Connection connection, long groupId) throws SQLException {
        String sql = """
                SELECT member_id, group_id, member_name, turn_order, paid_out
                FROM members
                WHERE group_id = ?
                ORDER BY turn_order
                """;
        List<Member> members = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, groupId);

            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    members.add(new Member(
                            results.getLong("member_id"),
                            results.getLong("group_id"),
                            results.getString("member_name"),
                            results.getInt("turn_order"),
                            results.getInt("paid_out") == 1));
                }
            }
        }

        return members;
    }

    public void setPaidOut(Connection connection, long memberId, boolean paidOut) throws SQLException {
        String sql = "UPDATE members SET paid_out = ? WHERE member_id = ?";

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, paidOut ? 1 : 0);
            statement.setLong(2, memberId);

            if (statement.executeUpdate() != 1) {
                throw new SQLException("Could not update payout status because the member was not found.");
            }
        }
    }

    private static long readGeneratedId(PreparedStatement statement, String recordName) throws SQLException {
        try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
            if (!generatedKeys.next()) {
                throw new SQLException("Creating the " + recordName + " did not return an ID.");
            }
            return generatedKeys.getLong(1);
        }
    }

    private static SavingsGroup readGroup(ResultSet results) throws SQLException {
        return new SavingsGroup(
                results.getLong("group_id"),
                results.getString("group_name"),
                readAmount(results, "contribution_amount"),
                results.getString("penalty_type"),
                readAmount(results, "penalty_rate"));
    }

    private static BigDecimal readAmount(ResultSet results, String columnName) throws SQLException {
        String amountText = results.getString(columnName);
        try {
            return new BigDecimal(amountText);
        } catch (NumberFormatException exception) {
            throw new SQLException("Invalid decimal value in " + columnName + ".", exception);
        }
    }
}
