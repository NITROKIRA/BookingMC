package com.ticketbooking.paymentservice.service;

import com.ticketbooking.paymentservice.config.PaymentProperties;
import com.ticketbooking.paymentservice.dto.PaymentRequest;
import com.ticketbooking.paymentservice.dto.PaymentResponse;
import com.ticketbooking.paymentservice.entity.Payment;
import com.ticketbooking.paymentservice.entity.PaymentStatus;
import com.ticketbooking.paymentservice.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final PaymentRepository paymentRepository;
    private final PaymentProperties paymentProperties;

    @Transactional
    public PaymentResponse charge(PaymentRequest req) {
        if (paymentRepository.findByBookingId(req.bookingId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment already exists for booking " + req.bookingId());
        }
        boolean failed = req.simulateFailure()
                || paymentProperties.simulateFailure()
                || req.amount().compareTo(ZERO) <= 0;
        Payment payment = paymentRepository.save(Payment.builder()
                .bookingId(req.bookingId())
                .userId(req.userId())
                .amount(req.amount())
                .status(failed ? PaymentStatus.FAILED : PaymentStatus.SUCCESS)
                .transactionId(UUID.randomUUID().toString())
                .build());
        return toResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getByBookingId(Long bookingId) {
        return paymentRepository.findByBookingId(bookingId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found for booking " + bookingId));
    }

    @Transactional(readOnly = true)
    public PaymentResponse getById(Long id) {
        return paymentRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found: " + id));
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getBookingId(),
                payment.getTransactionId(),
                payment.getStatus().name(),
                payment.getAmount(),
                payment.getCreatedAt()
        );
    }
}
