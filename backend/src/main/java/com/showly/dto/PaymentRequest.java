package com.showly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PaymentRequest(
        @NotBlank @Size(max = 100) String paymentId,
        @NotBlank String showId,
        @Size(min = 1, max = 12)
        List<@Pattern(regexp = "^[A-Z][1-9][0-9]?$") String> seatLabels) {
}
