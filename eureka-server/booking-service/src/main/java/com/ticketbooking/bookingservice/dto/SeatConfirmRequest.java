package com.ticketbooking.bookingservice.dto;

import java.util.List;

public record SeatConfirmRequest(
        Long showId,
        List<String> seatNumbers,
        Long bookingId,
        Long userId
) {
}
