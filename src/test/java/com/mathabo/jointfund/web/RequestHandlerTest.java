package com.mathabo.jointfund.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.mathabo.jointfund.dao.DatabaseConnection;
import com.mathabo.jointfund.dao.DatabaseSchema;
import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;
import com.mathabo.jointfund.service.FundService;
import com.sun.net.httpserver.HttpServer;

class RequestHandlerTest {
    @TempDir
    Path temporaryDirectory;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private HttpServer server;
    private URI baseUri;
    private FundService fundService;
    private SavingsGroup group;
    private Member member;

    @BeforeEach
    void setUp() throws IOException, SQLException {
        DatabaseConnection databaseConnection =
                new DatabaseConnection(temporaryDirectory.resolve("jointfund.db"));
        try (Connection connection = databaseConnection.open()) {
            DatabaseSchema.initialize(connection);
        }

        fundService = new FundService(databaseConnection);
        group = fundService.createGroup("Saturday Savings", new BigDecimal("250.00"),
                "FLAT", new BigDecimal("10.00"));
        member = fundService.addMember(group.getGroupId(), "Thandi", 1);

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", new RequestHandler(fundService));
        server.start();
        baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void showsTheGroupDashboardAndLoadsTheStylesheet() throws IOException, InterruptedException {
        HttpResponse<String> page = httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve("/")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> stylesheet = httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve("/style.css")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("<h1>JointFund</h1>"));
        assertTrue(page.body().contains("Saturday Savings"));
        assertTrue(page.body().contains("action=\"/deposit\""));
        assertEquals(200, stylesheet.statusCode());
        assertTrue(stylesheet.body().contains(".group-card"));
    }

    @Test
    void acceptsDepositFormAndRedirectsBackToTheDashboard() throws IOException, InterruptedException {
        String form = "groupId=" + group.getGroupId()
                + "&memberId=" + member.getMemberId()
                + "&amount=250.00";
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve("/deposit"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(303, response.statusCode());
        assertTrue(response.headers().firstValue("Location").orElseThrow()
                .contains("Deposit+recorded."));

        HttpResponse<String> page = httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve("/")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertTrue(page.body().contains("DEPOSIT"));
        assertTrue(page.body().contains("R250.00"));
    }

    @Test
    void handlesGroupMemberPenaltyAndPayoutForms() throws IOException, InterruptedException, SQLException {
        assertEquals(303, postForm("/group",
                "groupName=New+Group&contributionAmount=100.00&penaltyType=PERCENT&penaltyRate=5.00")
                .statusCode());
        SavingsGroup newGroup = fundService.getGroups().get(1);

        assertEquals(303, postForm("/member",
                "groupId=" + newGroup.getGroupId() + "&memberName=Amina&turnOrder=1").statusCode());
        Member newMember = fundService.getMembersByGroup(newGroup.getGroupId()).get(0);

        assertEquals(303, postForm("/penalty",
                "groupId=" + newGroup.getGroupId() + "&memberId=" + newMember.getMemberId()).statusCode());
        assertEquals(303, postForm("/payout",
                "groupId=" + newGroup.getGroupId()).statusCode());

        HttpResponse<String> page = httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve("/")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertTrue(page.body().contains("New Group"));
        assertTrue(page.body().contains("PENALTY"));
        assertTrue(page.body().contains("PAYOUT"));
        assertTrue(page.body().contains("Paid out"));
        assertTrue(page.body().contains("action=\"/cycle\""));

        assertEquals(303, postForm("/cycle", "groupId=" + newGroup.getGroupId()).statusCode());
        HttpResponse<String> nextCyclePage = httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve("/")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertTrue(nextCyclePage.body().contains("Waiting"));
    }

    @Test
    void returnsBadRequestForAnInvalidContribution() throws IOException, InterruptedException {
        String form = "groupId=" + group.getGroupId()
                + "&memberId=" + member.getMemberId()
                + "&amount=249.99";
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve("/deposit"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("must match the group&#39;s contribution amount"));
    }

    private HttpResponse<String> postForm(String path, String form)
            throws IOException, InterruptedException {
        return httpClient.send(
                HttpRequest.newBuilder(baseUri.resolve(path))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
