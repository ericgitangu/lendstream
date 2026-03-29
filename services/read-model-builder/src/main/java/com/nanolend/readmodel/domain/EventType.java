package com.nanolend.readmodel.domain;

public final class EventType {

    private EventType() {}

    public static final String LOAN_CREATED = "LOAN_CREATED";
    public static final String LOAN_SCORING = "LOAN_SCORING";
    public static final String LOAN_SCORED = "LOAN_SCORED";
    public static final String LOAN_APPROVED = "LOAN_APPROVED";
    public static final String LOAN_REJECTED = "LOAN_REJECTED";
    public static final String LOAN_COMPLETED = "LOAN_COMPLETED";
    public static final String LOAN_FAILED = "LOAN_FAILED";
    public static final String LOAN_CANCELLED = "LOAN_CANCELLED";
    public static final String LOAN_REPAYMENT = "LOAN_REPAYMENT";
    public static final String LOAN_TOPUP_CREATED = "LOAN_TOPUP_CREATED";
}
