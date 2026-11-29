package com.showly.exception;

public class BookingOwnershipException extends RuntimeException {
    public BookingOwnershipException() {
        super("Booking does not belong to the authenticated user");
    }
}
