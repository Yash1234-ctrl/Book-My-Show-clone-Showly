package com.showly.dto;

import java.time.Instant;
import java.util.List;

public record HoldResponse(String showId, List<String> seatLabels, Instant heldUntil) {
}
