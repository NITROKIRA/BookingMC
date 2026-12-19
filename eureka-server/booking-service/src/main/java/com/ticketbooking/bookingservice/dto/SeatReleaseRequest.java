package com.ticketbooking.bookingservice.dto;

import java.util.List;

public record SeatReleaseRequest(
        Long showId,
        List<String> seatNumbers,
        Long userId
) {
}
