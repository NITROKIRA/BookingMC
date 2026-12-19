package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShowRequest(
        @NotNull Long movieId,
        @NotNull Long screenId,
        @NotNull @Future LocalDateTime startTime,
        @NotNull @Positive BigDecimal price) {}
