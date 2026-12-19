package com.ticketbooking.bookingservice.dto;

import java.util.List;

public record SeatLockRequest(
        Long showId,
        List<String> seatNumbers,
        Long userId
) {
}
