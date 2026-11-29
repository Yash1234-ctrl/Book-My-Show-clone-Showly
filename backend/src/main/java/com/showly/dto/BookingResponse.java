package com.showly.dto;

import com.showly.model.Booking;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BookingResponse(String id, String showId, List<String> seats,
                              BigDecimal totalAmount, BigDecimal ticketSubtotal,
                              BigDecimal convenienceFee, BigDecimal taxAmount,
                              Booking.Status status,
                              Instant createdAt, String paymentId) {

    public static BookingResponse from(Booking booking) {
        return new BookingResponse(booking.getId(), booking.getShowId(), booking.getSeats(),
                booking.getTotalAmount(), booking.getTicketSubtotal(), booking.getConvenienceFee(),
                booking.getTaxAmount(), booking.getStatus(), booking.getCreatedAt(), booking.getPaymentId());
    }
}
