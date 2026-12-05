package com.mathabo.jointfund.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseSchema {
    private static final String CREATE_SAVINGS_GROUPS_TABLE = """
            CREATE TABLE IF NOT EXISTS savings_groups (
                group_id INTEGER PRIMARY KEY AUTOINCREMENT,
                group_name TEXT NOT NULL CHECK (length(trim(group_name)) > 0),
                contribution_amount TEXT NOT NULL CHECK (length(trim(contribution_amount)) > 0),
                penalty_type TEXT NOT NULL CHECK (penalty_type IN ('FLAT', 'PERCENT')),
                penalty_rate TEXT NOT NULL CHECK (length(trim(penalty_rate)) > 0)
            )
            """;

    private static final String CREATE_MEMBERS_TABLE = """
            CREATE TABLE IF NOT EXISTS members (
                member_id INTEGER PRIMARY KEY AUTOINCREMENT,
                group_id INTEGER NOT NULL,
                member_name TEXT NOT NULL CHECK (length(trim(member_name)) > 0),
                turn_order INTEGER NOT NULL CHECK (turn_order > 0),
                paid_out INTEGER NOT NULL DEFAULT 0 CHECK (paid_out IN (0, 1)),
                UNIQUE (group_id, member_id),
                UNIQUE (group_id, turn_order),
                FOREIGN KEY (group_id) REFERENCES savings_groups(group_id) ON DELETE RESTRICT
            )
            """;

    private static final String CREATE_TRANSACTIONS_TABLE = """
            CREATE TABLE IF NOT EXISTS transactions (
                tx_id INTEGER PRIMARY KEY AUTOINCREMENT,
                group_id INTEGER NOT NULL,
                member_id INTEGER NOT NULL,
                tx_type TEXT NOT NULL CHECK (tx_type IN ('DEPOSIT', 'PENALTY', 'PAYOUT')),
                amount TEXT NOT NULL CHECK (length(trim(amount)) > 0),
                tx_date TEXT NOT NULL,
                previous_hash TEXT NOT NULL,
                current_hash TEXT NOT NULL,
                FOREIGN KEY (group_id) REFERENCES savings_groups(group_id) ON DELETE RESTRICT,
                FOREIGN KEY (member_id) REFERENCES members(member_id) ON DELETE RESTRICT,
                FOREIGN KEY (group_id, member_id)
                    REFERENCES members(group_id, member_id) ON DELETE RESTRICT
            )
            """;

    private static final String CREATE_TRANSACTIONS_GROUP_MEMBER_INDEX = """
            CREATE INDEX IF NOT EXISTS idx_transactions_group_member
            ON transactions(group_id, member_id)
            """;

    private DatabaseSchema() {
    }

    public static void initialize(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(CREATE_SAVINGS_GROUPS_TABLE);
            statement.execute(CREATE_MEMBERS_TABLE);
            statement.execute(CREATE_TRANSACTIONS_TABLE);
            statement.execute(CREATE_TRANSACTIONS_GROUP_MEMBER_INDEX);
        }
    }
}
