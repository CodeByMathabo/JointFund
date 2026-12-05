package com.mathabo.jointfund.dao;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

public class DatabaseConnection {
    private final String url;

    public DatabaseConnection() {
        this("jdbc:sqlite:jointfund.db");
    }

    public DatabaseConnection(Path databasePath) {
        this("jdbc:sqlite:" + Objects.requireNonNull(databasePath, "databasePath").toAbsolutePath());
    }

    DatabaseConnection(String url) {
        this.url = url;
    }

    public Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(url);

        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException e) {
            try {
                connection.close();
            } catch (SQLException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }

        return connection;
    }
}
