package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record MovieRequest(
        @NotBlank String title,
        String description,
        @NotBlank String language,
        @NotBlank String genre,
        @NotNull @Positive Integer durationMinutes,
        LocalDate releaseDate) {}
