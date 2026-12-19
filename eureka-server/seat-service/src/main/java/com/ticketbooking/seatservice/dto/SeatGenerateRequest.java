package com.ticketbooking.seatservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record SeatGenerateRequest(
        @NotNull @Min(1) @Max(26) Integer rowCount,
        @NotNull @Min(1) @Max(50) Integer seatsPerRow,
        @NotNull @Positive BigDecimal price) {
}
