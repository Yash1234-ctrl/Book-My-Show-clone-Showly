package com.showly.dto;

import com.showly.model.ShowSeat;
import java.math.BigDecimal;
import java.time.Instant;

public record ShowSeatResponse(String seatLabel, String tier, BigDecimal price, ShowSeat.Status status,
                               Instant heldUntil) {

    public static ShowSeatResponse from(ShowSeat seat, BigDecimal price) {
        return new ShowSeatResponse(seat.getSeatLabel(), seat.getTier(), price,
                seat.getStatus(), seat.getHeldUntil());
    }
}
