package com.showly.exception;

public class HoldExpiredException extends RuntimeException {
    public HoldExpiredException(String seatLabel) {
        super("Seat hold is missing or expired: " + seatLabel);
    }
}
