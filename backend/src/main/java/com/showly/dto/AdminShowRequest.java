package com.showly.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record AdminShowRequest(
        @NotBlank String movieId,
        @NotBlank String theatreId,
        @NotBlank String screenName,
        @NotNull @Future Instant startTime,
        @NotEmpty Map<@NotBlank String, @NotNull @DecimalMin("0.01") BigDecimal> priceByTier) {
}
