package com.ticketbooking.bookingservice.dto;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        Long userId,
        Long bookingId,
        String type,
        String message,
        String status,
        LocalDateTime createdAt
) {
}
