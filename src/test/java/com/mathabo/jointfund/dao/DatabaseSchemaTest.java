package com.mathabo.jointfund.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;

class DatabaseSchemaTest {
    @Test
    void initializesSchemaIdempotentlyAndPreservesDecimalText() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            DatabaseSchema.initialize(connection);

            long groupId = insertGroup(connection, "Saturday Savings", "250.00", "FLAT", "10.00");
            long memberId = insertMember(connection, groupId, "Thabo", 1);
            insertTransaction(connection, groupId, memberId, "DEPOSIT", "250.00",
                    "2026-12-05T11:00:00", "0".repeat(64), "a".repeat(64));

            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT savings_groups.contribution_amount, transactions.amount,
                           transactions.tx_date, transactions.previous_hash, transactions.current_hash
                    FROM transactions
                    JOIN savings_groups ON savings_groups.group_id = transactions.group_id
                    WHERE transactions.member_id = ?
                    """)) {
                statement.setLong(1, memberId);

                try (ResultSet result = statement.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("250.00", result.getString("contribution_amount"));
                    assertEquals(new BigDecimal("250.00"), new BigDecimal(result.getString("amount")));
                    assertEquals("2026-12-05T11:00:00", result.getString("tx_date"));
                    assertEquals("0".repeat(64), result.getString("previous_hash"));
                    assertEquals("a".repeat(64), result.getString("current_hash"));
                }
            }
        }
    }

    @Test
    void rejectsInvalidPenaltyTypesMemberValuesAndTransactionTypes() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            assertThrows(SQLException.class, () ->
                    insertGroup(connection, "Invalid Group", "250.00", "PERCENTAGE", "10.00"));

            long groupId = insertGroup(connection, "Saturday Savings", "250.00", "PERCENT", "10.00");

            assertThrows(SQLException.class, () ->
                    insertMember(connection, groupId, "Amina", 0));

            long memberId = insertMember(connection, groupId, "Amina", 1);
            assertThrows(SQLException.class, () ->
                    insertMember(connection, groupId, "Thandi", 1));

            assertThrows(SQLException.class, () ->
                    insertTransaction(connection, groupId, memberId, "WITHDRAWAL", "10.00",
                            "2026-12-05T11:00:00", "0".repeat(64), "b".repeat(64)));
        }
    }

    @Test
    void transactionGroupMustMatchMembersGroup() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            long firstGroupId = insertGroup(connection, "First Group", "250.00", "FLAT", "10.00");
            long secondGroupId = insertGroup(connection, "Second Group", "300.00", "PERCENT", "5.00");
            long memberId = insertMember(connection, firstGroupId, "Amina", 1);

            assertThrows(SQLException.class, () ->
                    insertTransaction(connection, secondGroupId, memberId, "DEPOSIT", "250.00",
                            "2026-12-05T11:00:00", "0".repeat(64), "c".repeat(64)));
        }
    }

    @Test
    void preventsDeletingMemberWithTransactionHistory() throws SQLException {
        try (Connection connection = openInitializedConnection()) {
            long groupId = insertGroup(connection, "Saturday Savings", "250.00", "FLAT", "10.00");
            long memberId = insertMember(connection, groupId, "Amina", 1);
            insertTransaction(connection, groupId, memberId, "DEPOSIT", "250.00",
                    "2026-12-05T11:00:00", "0".repeat(64), "d".repeat(64));

            try (PreparedStatement statement =
                         connection.prepareStatement("DELETE FROM members WHERE member_id = ?")) {
                statement.setLong(1, memberId);
                assertThrows(SQLException.class, statement::executeUpdate);
            }
        }
    }

    private static Connection openInitializedConnection() throws SQLException {
        Connection connection = new DatabaseConnection("jdbc:sqlite::memory:").open();
        DatabaseSchema.initialize(connection);
        return connection;
    }

    private static long insertGroup(Connection connection, String name, String contributionAmount,
                                    String penaltyType, String penaltyRate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO savings_groups (group_name, contribution_amount, penalty_type, penalty_rate)
                VALUES (?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, contributionAmount);
            statement.setString(3, penaltyType);
            statement.setString(4, penaltyRate);
            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new SQLException("Creating a savings group did not return an ID.");
                }
                return generatedKeys.getLong(1);
            }
        }
    }

    private static long insertMember(Connection connection, long groupId, String name, int turnOrder)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO members (group_id, member_name, turn_order)
                VALUES (?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, groupId);
            statement.setString(2, name);
            statement.setInt(3, turnOrder);
            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new SQLException("Creating a member did not return an ID.");
                }
                return generatedKeys.getLong(1);
            }
        }
    }

    private static void insertTransaction(Connection connection, long groupId, long memberId, String type,
                                          String amount, String date, String previousHash, String currentHash)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO transactions (
                    group_id, member_id, tx_type, amount, tx_date, previous_hash, current_hash
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setLong(1, groupId);
            statement.setLong(2, memberId);
            statement.setString(3, type);
            statement.setString(4, amount);
            statement.setString(5, date);
            statement.setString(6, previousHash);
            statement.setString(7, currentHash);
            statement.executeUpdate();
        }
    }
}
