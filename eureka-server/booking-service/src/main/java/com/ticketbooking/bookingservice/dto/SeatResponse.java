package com.ticketbooking.bookingservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SeatResponse(
        Long id,
        Long showId,
        String seatNumber,
        String status,
        BigDecimal price,
        String lockedBy,
        LocalDateTime lockExpiresAt
) {
}
