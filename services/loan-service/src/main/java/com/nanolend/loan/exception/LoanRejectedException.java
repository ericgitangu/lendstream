package com.nanolend.loan.exception;

public class LoanRejectedException extends RuntimeException {

    public LoanRejectedException(String message) {
        super(message);
    }
}
