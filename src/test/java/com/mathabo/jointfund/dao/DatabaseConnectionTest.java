package com.mathabo.jointfund.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;

class DatabaseConnectionTest {
    @Test
    void opensConnectionWithForeignKeysEnabled() throws SQLException {
        DatabaseConnection database = new DatabaseConnection("jdbc:sqlite::memory:");

        try (Connection connection = database.open();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            assertTrue(result.next());
            assertEquals(1, result.getInt(1));
        }
    }
}
