package com.nanolend.loan.exception;

public class LoanNotRepayableException extends RuntimeException {

    public LoanNotRepayableException(String message) {
        super(message);
    }
}
