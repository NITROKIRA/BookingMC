package com.ticketbooking.bookingservice.dto;

public record NotificationRequest(
        Long userId,
        Long bookingId,
        String type,
        String message
) {
}
