package com.mathabo.jointfund.web;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;
import com.mathabo.jointfund.model.Transaction;
import com.mathabo.jointfund.service.FundService;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

public final class RequestHandler implements HttpHandler {
    private final FundService fundService;
    private final FormParser formParser = new FormParser();
    private final HtmlView htmlView = new HtmlView();

    public RequestHandler(FundService fundService) {
        this.fundService = Objects.requireNonNull(fundService, "fundService");
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            if (method.equals("GET")) {
                if (path.equals("/style.css")) {
                    sendStylesheet(exchange);
                } else if (path.equals("/")) {
                    showDashboard(exchange);
                } else {
                    sendError(exchange, HttpURLConnection.HTTP_NOT_FOUND,
                            "The requested page was not found.");
                }
            } else if (method.equals("POST")) {
                handleFormSubmission(exchange, path);
            } else {
                sendError(exchange, HttpURLConnection.HTTP_BAD_METHOD, "This request method is not supported.");
            }
        } catch (IllegalArgumentException exception) {
            sendError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, exception.getMessage());
        } catch (IllegalStateException exception) {
            sendError(exchange, HttpURLConnection.HTTP_CONFLICT, exception.getMessage());
        } catch (SQLException exception) {
            System.err.println("JointFund database request failed: " + exception.getMessage());
            sendError(exchange, HttpURLConnection.HTTP_INTERNAL_ERROR,
                    "A database error occurred. Please try again.");
        } finally {
            exchange.close();
        }
    }

    private void showDashboard(HttpExchange exchange) throws SQLException, IOException {
        String message = "";
        String query = exchange.getRequestURI().getRawQuery();
        if (query != null) {
            message = formParser.parse(query).getOrDefault("message", "");
        }

        List<SavingsGroup> groups = fundService.getGroups();
        Map<Long, List<Member>> membersByGroup = new HashMap<>();
        Map<Long, BigDecimal> balancesByGroup = new HashMap<>();
        Map<Long, List<Transaction>> transactionsByGroup = new HashMap<>();

        for (SavingsGroup group : groups) {
            long groupId = group.getGroupId();
            membersByGroup.put(groupId, fundService.getMembersByGroup(groupId));
            balancesByGroup.put(groupId, fundService.getAvailableBalance(groupId));
            transactionsByGroup.put(groupId, fundService.getTransactionsByGroup(groupId));
        }

        sendHtml(exchange, HttpURLConnection.HTTP_OK,
                htmlView.renderDashboard(groups, membersByGroup, balancesByGroup, transactionsByGroup, message));
    }

    private void handleFormSubmission(HttpExchange exchange, String path) throws IOException, SQLException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null
                || !contentType.toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded")) {
            throw new IllegalArgumentException("Submit the form using the standard HTML form format.");
        }

        Map<String, String> form = formParser.parse(exchange.getRequestBody());
        String message = switch (path) {
            case "/group" -> createGroup(form);
            case "/member" -> addMember(form);
            case "/deposit" -> recordDeposit(form);
            case "/penalty" -> recordPenalty(form);
            case "/payout" -> payNextMember(form);
            case "/cycle" -> startNextCycle(form);
            default -> null;
        };

        if (message == null) {
            sendError(exchange, HttpURLConnection.HTTP_NOT_FOUND, "The requested page was not found.");
            return;
        }

        String location = "/?message=" + URLEncoder.encode(message, StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(HttpURLConnection.HTTP_SEE_OTHER, -1);
    }

    private String createGroup(Map<String, String> form) throws SQLException {
        fundService.createGroup(requiredText(form, "groupName"),
                requiredDecimal(form, "contributionAmount"),
                requiredText(form, "penaltyType"),
                requiredDecimal(form, "penaltyRate"));
        return "Savings group created.";
    }

    private String addMember(Map<String, String> form) throws SQLException {
        fundService.addMember(requiredLong(form, "groupId"),
                requiredText(form, "memberName"),
                requiredInt(form, "turnOrder"));
        return "Member added.";
    }

    private String recordDeposit(Map<String, String> form) throws SQLException {
        fundService.recordDeposit(requiredLong(form, "groupId"),
                requiredLong(form, "memberId"),
                requiredDecimal(form, "amount"));
        return "Deposit recorded.";
    }

    private String recordPenalty(Map<String, String> form) throws SQLException {
        fundService.recordPenalty(requiredLong(form, "groupId"), requiredLong(form, "memberId"));
        return "Penalty recorded.";
    }

    private String payNextMember(Map<String, String> form) throws SQLException {
        fundService.payNextMember(requiredLong(form, "groupId"));
        return "Payout recorded.";
    }

    private String startNextCycle(Map<String, String> form) throws SQLException {
        fundService.startNextCycle(requiredLong(form, "groupId"));
        return "Next payout cycle started.";
    }

    private static String requiredText(Map<String, String> form, String name) {
        String value = form.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Please provide " + name + ".");
        }
        return value.trim();
    }

    private static BigDecimal requiredDecimal(Map<String, String> form, String name) {
        try {
            return new BigDecimal(requiredText(form, name));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Please enter a valid number for " + name + ".");
        }
    }

    private static long requiredLong(Map<String, String> form, String name) {
        try {
            long value = Long.parseLong(requiredText(form, name));
            if (value <= 0) {
                throw new IllegalArgumentException(name + " must be greater than zero.");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Please enter a whole number for " + name + ".");
        }
    }

    private static int requiredInt(Map<String, String> form, String name) {
        try {
            int value = Integer.parseInt(requiredText(form, name));
            if (value <= 0) {
                throw new IllegalArgumentException(name + " must be greater than zero.");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Please enter a whole number for " + name + ".");
        }
    }

    private void sendStylesheet(HttpExchange exchange) throws IOException {
        try (InputStream input = RequestHandler.class.getResourceAsStream("/style.css")) {
            if (input == null) {
                throw new IOException("The JointFund stylesheet could not be found.");
            }
            sendBytes(exchange, HttpURLConnection.HTTP_OK, "text/css; charset=UTF-8", input.readAllBytes());
        }
    }

    private void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        sendHtml(exchange, statusCode, htmlView.renderError(message));
    }

    private static void sendHtml(HttpExchange exchange, int statusCode, String html) throws IOException {
        sendBytes(exchange, statusCode, "text/html; charset=UTF-8", html.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendBytes(HttpExchange exchange, int statusCode, String contentType, byte[] content)
            throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", contentType);
        headers.set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(statusCode, content.length);

        try (OutputStream responseBody = exchange.getResponseBody()) {
            responseBody.write(content);
        }
    }
}
