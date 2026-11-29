package com.showly.dto;

import java.math.BigDecimal;
import java.util.List;

public record AdminStatsResponse(long ticketsSold, BigDecimal revenue,
                                 List<ShowOccupancy> shows) {

    public record ShowOccupancy(String showId, String movieId, String theatreId,
                                long bookedSeats, long totalSeats, double occupancyPercent) {
    }
}
