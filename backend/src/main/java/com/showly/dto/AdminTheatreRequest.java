package com.showly.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AdminTheatreRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 120) String city,
        @NotEmpty @Size(max = 50) List<@Valid ScreenRequest> screens) {

    public record ScreenRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull @Valid SeatLayoutRequest seatLayout) {
    }

    public record SeatLayoutRequest(
            @Min(1) @Max(26) int rows,
            @Min(1) @Max(50) int seatsPerRow,
            @NotEmpty @Size(max = 26) List<@Valid TierRequest> tiers) {
    }

    public record TierRequest(
            @NotBlank @Size(max = 30) String rowStart,
            @NotBlank @Size(max = 30) String rowEnd,
            @NotBlank @Size(max = 50) String tier) {
    }
}
