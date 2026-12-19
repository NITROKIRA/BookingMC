package com.ticketbooking.bookingservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record BookingResponse(
        Long id,
        Long userId,
        Long showId,
        String status,
        BigDecimal totalAmount,
        List<String> seatNumbers,
        LocalDateTime createdAt,
        LocalDateTime expiresAt
) {
}
