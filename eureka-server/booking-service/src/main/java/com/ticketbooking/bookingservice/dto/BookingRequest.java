package com.ticketbooking.bookingservice.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record BookingRequest(
        @NotNull Long showId,
        @NotEmpty List<String> seatNumbers
) {
}
