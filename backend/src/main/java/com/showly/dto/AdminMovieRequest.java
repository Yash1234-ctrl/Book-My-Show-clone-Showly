package com.showly.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminMovieRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 80) String language,
        @NotBlank @Size(max = 100) String genre,
        @Min(1) int durationMins,
        @NotNull @Min(1888) @Max(2100) Integer releaseYear,
        @Size(max = 1000) String posterUrl,
        @Size(max = 5000) String description) {
}
