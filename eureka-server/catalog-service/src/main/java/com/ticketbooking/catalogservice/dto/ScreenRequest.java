package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.*;

public record ScreenRequest(
        @NotNull Long venueId,
        @NotBlank String name,
        @NotNull @Min(1) @Max(26) Integer rowCount,
        @NotNull @Min(1) @Max(50) Integer seatsPerRow) {}
