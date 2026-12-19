package com.ticketbooking.paymentservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long bookingId,
        String transactionId,
        String status,
        BigDecimal amount,
        LocalDateTime createdAt
) {
}
