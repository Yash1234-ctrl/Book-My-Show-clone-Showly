package com.showly.exception;

public class SeatUnavailableException extends RuntimeException {
    public SeatUnavailableException(String seatLabel) {
        super("Seat is not available: " + seatLabel);
    }
}
