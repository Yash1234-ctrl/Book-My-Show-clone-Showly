package com.showly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PosterOverrideRequest(@NotBlank @Size(max = 2000) String posterUrl) {
}
