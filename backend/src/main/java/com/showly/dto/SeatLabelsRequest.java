package com.showly.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SeatLabelsRequest(
        @NotEmpty @Size(max = 12)
        List<@Pattern(regexp = "^[A-Z][1-9][0-9]?$") String> seatLabels) {
}
