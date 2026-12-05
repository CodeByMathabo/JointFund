package com.mathabo.jointfund.model;

public final class Member {
    private final long memberId;
    private final long groupId;
    private final String memberName;
    private final int turnOrder;
    private final boolean paidOut;

    public Member(long memberId, long groupId, String memberName, int turnOrder, boolean paidOut) {
        this.memberId = memberId;
        this.groupId = groupId;
        this.memberName = memberName;
        this.turnOrder = turnOrder;
        this.paidOut = paidOut;
    }

    public long getMemberId() {
        return memberId;
    }

    public long getGroupId() {
        return groupId;
    }

    public String getMemberName() {
        return memberName;
    }

    public int getTurnOrder() {
        return turnOrder;
    }

    public boolean hasBeenPaidOut() {
        return paidOut;
    }
}
