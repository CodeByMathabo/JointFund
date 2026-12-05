package com.mathabo.jointfund.model;

import java.math.BigDecimal;

public final class SavingsGroup {
    private final long groupId;
    private final String groupName;
    private final BigDecimal contributionAmount;
    private final String penaltyType;
    private final BigDecimal penaltyRate;

    public SavingsGroup(long groupId, String groupName, BigDecimal contributionAmount,
                        String penaltyType, BigDecimal penaltyRate) {
        this.groupId = groupId;
        this.groupName = groupName;
        this.contributionAmount = contributionAmount;
        this.penaltyType = penaltyType;
        this.penaltyRate = penaltyRate;
    }

    public long getGroupId() {
        return groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public BigDecimal getContributionAmount() {
        return contributionAmount;
    }

    public String getPenaltyType() {
        return penaltyType;
    }

    public BigDecimal getPenaltyRate() {
        return penaltyRate;
    }
}
