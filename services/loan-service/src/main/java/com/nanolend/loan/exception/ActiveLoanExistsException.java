package com.nanolend.loan.exception;

public class ActiveLoanExistsException extends RuntimeException {

    public ActiveLoanExistsException(String message) {
        super(message);
    }
}
