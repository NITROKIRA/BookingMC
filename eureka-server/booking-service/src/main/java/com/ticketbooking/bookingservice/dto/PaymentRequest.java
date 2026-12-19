package com.ticketbooking.bookingservice.dto;

import java.math.BigDecimal;

public record PaymentRequest(
        Long bookingId,
        Long userId,
        BigDecimal amount,
        boolean simulateFailure
) {
}
