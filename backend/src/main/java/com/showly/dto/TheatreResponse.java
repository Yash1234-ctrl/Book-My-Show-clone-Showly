package com.showly.dto;

import com.showly.model.Theatre;
import java.util.List;

public record TheatreResponse(String id, String name, String city, List<ScreenResponse> screens) {

    public static TheatreResponse from(Theatre theatre) {
        return new TheatreResponse(theatre.getId(), theatre.getName(), theatre.getCity(),
                theatre.getScreens().stream().map(screen -> new ScreenResponse(screen.getName(),
                        new SeatLayoutResponse(screen.getSeatLayout().getRows(),
                                screen.getSeatLayout().getSeatsPerRow(),
                                screen.getSeatLayout().getTiers().stream()
                                        .map(tier -> new TierResponse(tier.getRowStart(),
                                                tier.getRowEnd(), tier.getTier()))
                                        .toList())))
                        .toList());
    }

    public record ScreenResponse(String name, SeatLayoutResponse seatLayout) {
    }

    public record SeatLayoutResponse(int rows, int seatsPerRow, List<TierResponse> tiers) {
    }

    public record TierResponse(String rowStart, String rowEnd, String tier) {
    }
}
