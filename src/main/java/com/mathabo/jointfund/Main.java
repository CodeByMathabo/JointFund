package com.mathabo.jointfund;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

import com.mathabo.jointfund.dao.DatabaseConnection;
import com.mathabo.jointfund.dao.DatabaseSchema;
import com.mathabo.jointfund.service.FundService;
import com.mathabo.jointfund.web.WebServer;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) throws IOException, SQLException {
        DatabaseConnection databaseConnection = new DatabaseConnection();
        try (Connection connection = databaseConnection.open()) {
            DatabaseSchema.initialize(connection);
        }

        WebServer webServer = new WebServer(new FundService(databaseConnection));
        webServer.start();
    }
}
