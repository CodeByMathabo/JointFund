package com.mathabo.jointfund.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

import com.mathabo.jointfund.model.Member;
import com.mathabo.jointfund.model.SavingsGroup;
import com.mathabo.jointfund.model.Transaction;

public final class HtmlView {
    public String renderDashboard(List<SavingsGroup> groups, Map<Long, List<Member>> membersByGroup,
                                  Map<Long, BigDecimal> balancesByGroup,
                                  Map<Long, List<Transaction>> transactionsByGroup, String message) {
        StringBuilder page = new StringBuilder();
        page.append("""
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1">
                    <title>JointFund</title>
                    <link rel="stylesheet" href="/style.css">
                </head>
                <body>
                    <header class="site-header">
                        <div class="page-width">
                            <p class="eyebrow">Shared savings, made clear</p>
                            <h1>JointFund</h1>
                            <p>Manage contributions, penalties, and member payouts.</p>
                        </div>
                    </header>
                    <main class="page-width">
                """);

        if (message != null && !message.isBlank()) {
            page.append("<p class=\"notice\">").append(escapeHtml(message)).append("</p>");
        }

        appendCreateGroupForm(page);
        if (groups.isEmpty()) {
            page.append("<section class=\"empty-state\"><h2>No savings groups yet</h2>")
                    .append("<p>Create a group to get started.</p></section>");
        } else {
            for (SavingsGroup group : groups) {
                appendGroup(page, group,
                        membersByGroup.getOrDefault(group.getGroupId(), List.of()),
                        balancesByGroup.getOrDefault(group.getGroupId(), BigDecimal.ZERO),
                        transactionsByGroup.getOrDefault(group.getGroupId(), List.of()));
            }
        }

        page.append("""
                    </main>
                </body>
                </html>
                """);
        return page.toString();
    }

    public String renderError(String message) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1">
                    <title>JointFund - Request Error</title>
                    <link rel="stylesheet" href="/style.css">
                </head>
                <body>
                    <main class="page-width error-page">
                        <h1>Request could not be completed</h1>
                        <p class="error-message">"""
                + escapeHtml(message)
                + """
                        </p>
                        <a class="button-link" href="/">Return to JointFund</a>
                    </main>
                </body>
                </html>
                """;
    }

    private static void appendCreateGroupForm(StringBuilder page) {
        page.append("""
                <section class="panel">
                    <h2>Create a savings group</h2>
                    <form action="/group" method="post" class="form-grid">
                        <label>Group name
                            <input name="groupName" type="text" maxlength="80" required>
                        </label>
                        <label>Contribution amount (R)
                            <input name="contributionAmount" type="number" min="0.01" step="0.01" required>
                        </label>
                        <label>Penalty type
                            <select name="penaltyType" required>
                                <option value="FLAT">Flat amount</option>
                                <option value="PERCENT">Percentage</option>
                            </select>
                        </label>
                        <label>Penalty rate
                            <input name="penaltyRate" type="number" min="0" step="0.01" required>
                        </label>
                        <button type="submit">Create group</button>
                    </form>
                </section>
                """);
    }

    private static void appendGroup(StringBuilder page, SavingsGroup group, List<Member> members,
                                    BigDecimal balance, List<Transaction> transactions) {
        long groupId = group.getGroupId();
        page.append("<section class=\"group-card\">")
                .append("<div class=\"group-heading\"><div><p class=\"eyebrow\">Savings group</p><h2>")
                .append(escapeHtml(group.getGroupName()))
                .append("</h2></div><p class=\"balance\">Available balance <strong>")
                .append(formatMoney(balance))
                .append("</strong></p></div>")
                .append("<p class=\"group-details\">Contribution: ")
                .append(formatMoney(group.getContributionAmount()))
                .append(" | Penalty: ")
                .append(formatPenalty(group))
                .append("</p>");

        appendMembers(page, groupId, members);
        boolean cycleComplete = allMembersPaidOut(members);
        if (!hasMemberReceivedPayout(members)) {
            appendMemberForm(page, groupId);
        }
        if (cycleComplete) {
            appendNextCycleForm(page, groupId);
        } else if (!members.isEmpty()) {
            appendTransactionForms(page, groupId, members);
        }
        appendTransactions(page, transactions, members);
        page.append("</section>");
    }

    private static void appendMembers(StringBuilder page, long groupId, List<Member> members) {
        page.append("<h3>Members</h3>");
        if (members.isEmpty()) {
            page.append("<p>No members have been added.</p>");
            return;
        }

        page.append("<div class=\"table-wrap\"><table><thead><tr>")
                .append("<th>Name</th><th>Payout order</th><th>Status</th>")
                .append("</tr></thead><tbody>");
        for (Member member : members) {
            page.append("<tr><td>").append(escapeHtml(member.getMemberName()))
                    .append("</td><td>").append(member.getTurnOrder())
                    .append("</td><td>").append(member.hasBeenPaidOut() ? "Paid out" : "Waiting")
                    .append("</td></tr>");
        }
        page.append("</tbody></table></div>");
    }

    private static void appendNextCycleForm(StringBuilder page, long groupId) {
        page.append("""
                <div class="cycle-action">
                    <p>Every member has received a payout.</p>
                    <form action="/cycle" method="post">
                """)
                .append(hiddenGroupId(groupId))
                .append("""
                            <button type="submit">Start next cycle</button>
                        </form>
                    </div>
                    """);
    }

    private static void appendMemberForm(StringBuilder page, long groupId) {
        page.append("<form action=\"/member\" method=\"post\" class=\"form-grid compact-form\">")
                .append(hiddenGroupId(groupId))
                .append("""
                        <label>Member name
                            <input name="memberName" type="text" maxlength="80" required>
                        </label>
                        <label>Payout order
                            <input name="turnOrder" type="number" min="1" step="1" required>
                        </label>
                        <button type="submit">Add member</button>
                    </form>
                    """);
    }

    private static void appendTransactionForms(StringBuilder page, long groupId, List<Member> members) {
        page.append("<div class=\"action-grid\">");
        page.append("<form action=\"/deposit\" method=\"post\" class=\"action-form\">")
                .append("<h3>Record a deposit</h3>")
                .append(hiddenGroupId(groupId));
        appendMemberOptions(page, members);
        page.append("""
                        <label>Amount (R)
                            <input name="amount" type="number" min="0.01" step="0.01" required>
                        </label>
                        <button type="submit">Record deposit</button>
                    </form>
                    """);

        page.append("<form action=\"/penalty\" method=\"post\" class=\"action-form\">")
                .append("<h3>Record a manual penalty</h3>")
                .append(hiddenGroupId(groupId));
        appendMemberOptions(page, members);
        page.append("<button type=\"submit\">Apply penalty</button></form>");

        page.append("<form action=\"/payout\" method=\"post\" class=\"action-form\">")
                .append("<h3>Pay the next member</h3>")
                .append(hiddenGroupId(groupId))
                .append("<p>The next unpaid member receives the available balance.</p>")
                .append("<button type=\"submit\">Pay out balance</button></form>");
        page.append("</div>");
    }

    private static void appendMemberOptions(StringBuilder page, List<Member> members) {
        page.append("<label>Member<select name=\"memberId\" required>");
        for (Member member : members) {
            page.append("<option value=\"").append(member.getMemberId()).append("\">")
                    .append(escapeHtml(member.getMemberName()))
                    .append("</option>");
        }
        page.append("</select></label>");
    }

    private static void appendTransactions(StringBuilder page, List<Transaction> transactions,
                                           List<Member> members) {
        page.append("<h3>Transaction history</h3><p class=\"ledger-status\">Ledger verified</p>");
        if (transactions.isEmpty()) {
            page.append("<p>No transactions have been recorded.</p>");
            return;
        }

        page.append("<div class=\"table-wrap\"><table><thead><tr>")
                .append("<th>ID</th><th>Type</th><th>Member</th><th>Amount</th><th>Date</th>")
                .append("</tr></thead><tbody>");
        for (Transaction transaction : transactions) {
            page.append("<tr><td>").append(transaction.getTransactionId())
                    .append("</td><td>").append(transaction.getTransactionType().name())
                    .append("</td><td>").append(escapeHtml(findMemberName(members, transaction.getMemberId())))
                    .append("</td><td>").append(formatMoney(transaction.getAmount()))
                    .append("</td><td>").append(escapeHtml(transaction.getTransactionDate().toString()))
                    .append("</td></tr>");
        }
        page.append("</tbody></table></div>");
    }

    private static String hiddenGroupId(long groupId) {
        return "<input type=\"hidden\" name=\"groupId\" value=\"" + groupId + "\">";
    }

    private static String findMemberName(List<Member> members, long memberId) {
        for (Member member : members) {
            if (member.getMemberId() == memberId) {
                return member.getMemberName();
            }
        }
        return "Unknown member";
    }

    private static boolean hasMemberReceivedPayout(List<Member> members) {
        for (Member member : members) {
            if (member.hasBeenPaidOut()) {
                return true;
            }
        }
        return false;
    }

    private static boolean allMembersPaidOut(List<Member> members) {
        if (members.isEmpty()) {
            return false;
        }

        for (Member member : members) {
            if (!member.hasBeenPaidOut()) {
                return false;
            }
        }
        return true;
    }

    private static String formatMoney(BigDecimal amount) {
        return "R" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String formatPenalty(SavingsGroup group) {
        if ("FLAT".equals(group.getPenaltyType())) {
            return formatMoney(group.getPenaltyRate());
        }
        return group.getPenaltyRate().stripTrailingZeros().toPlainString() + "%";
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
