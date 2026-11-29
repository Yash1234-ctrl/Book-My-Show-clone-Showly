package com.showly.exception;

public class IdempotencyConflictException extends RuntimeException {
    public IdempotencyConflictException() {
        super("This payment ID has already been used for another booking");
    }
}
