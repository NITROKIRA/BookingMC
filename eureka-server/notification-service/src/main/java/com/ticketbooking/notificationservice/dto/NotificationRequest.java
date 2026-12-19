package com.ticketbooking.notificationservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record NotificationRequest(
        @NotNull Long userId,
        @NotNull Long bookingId,
        @NotBlank String type,
        @NotBlank String message
) {
}
