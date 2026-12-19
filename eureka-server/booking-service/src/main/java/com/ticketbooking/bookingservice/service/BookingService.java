package com.ticketbooking.bookingservice.service;

import com.ticketbooking.bookingservice.client.NotificationClient;
import com.ticketbooking.bookingservice.client.PaymentClient;
import com.ticketbooking.bookingservice.client.SeatClient;
import com.ticketbooking.bookingservice.dto.*;
import com.ticketbooking.bookingservice.entity.Booking;
import com.ticketbooking.bookingservice.entity.BookingSeat;
import com.ticketbooking.bookingservice.entity.BookingStatus;
import com.ticketbooking.bookingservice.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final SeatClient seatClient;
    private final PaymentClient paymentClient;
    private final NotificationClient notificationClient;

    @Value("${app.booking.lock-ttl-seconds}")
    private long lockTtlSeconds;

    @Transactional
    public BookingResponse create(Long userId, BookingRequest request) {
        String userIdHeader = String.valueOf(userId);
        List<SeatResponse> lockedSeats = seatClient.lock(
                new SeatLockRequest(request.showId(), request.seatNumbers(), userId),
                userIdHeader
        );

        BigDecimal totalAmount = lockedSeats.stream()
                .map(SeatResponse::price)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Booking booking = Booking.builder()
                .userId(userId)
                .showId(request.showId())
                .status(BookingStatus.PENDING)
                .totalAmount(totalAmount)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusSeconds(lockTtlSeconds))
                .build();

        for (String seatNumber : request.seatNumbers()) {
            booking.addSeat(BookingSeat.builder()
                    .seatNumber(seatNumber)
                    .booking(booking)
                    .build());
        }

        booking = bookingRepository.save(booking);

        try {
            PaymentResponse payment = paymentClient.charge(
                    new PaymentRequest(booking.getId(), userId, booking.getTotalAmount(), false)
            );
            if (!"SUCCESS".equals(payment.status())) {
                releaseSeats(request, userId);
                booking.setStatus(BookingStatus.CANCELLED);
                bookingRepository.save(booking);
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "Payment failed");
            }

            seatClient.confirm(
                    new SeatConfirmRequest(request.showId(), request.seatNumbers(), booking.getId(), userId),
                    userIdHeader
            );
            booking.setStatus(BookingStatus.CONFIRMED);
            bookingRepository.save(booking);

            try {
                notificationClient.create(new NotificationRequest(
                        userId,
                        booking.getId(),
                        "BOOKING_CONFIRMED",
                        "Booking " + booking.getId() + " confirmed"
                ));
            } catch (Exception ignored) {
            }

            return toResponse(booking);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            releaseSeats(request, userId);
            booking.setStatus(BookingStatus.CANCELLED);
            bookingRepository.save(booking);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Booking failed");
        }
    }

    @Transactional(readOnly = true)
    public BookingResponse getById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        return toResponse(booking);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(Long userId) {
        return bookingRepository.findByUserId(userId).stream()
                .sorted(Comparator.comparing(Booking::getCreatedAt).reversed())
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public BookingResponse cancel(Long id, Long userId) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (!booking.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed");
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending bookings can be cancelled");
        }

        List<String> seatNumbers = booking.getSeats().stream().map(BookingSeat::getSeatNumber).toList();
        seatClient.release(new SeatReleaseRequest(booking.getShowId(), seatNumbers, userId), String.valueOf(userId));
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        return toResponse(booking);
    }

    private void releaseSeats(BookingRequest request, Long userId) {
        try {
            seatClient.release(new SeatReleaseRequest(request.showId(), request.seatNumbers(), userId), String.valueOf(userId));
        } catch (Exception ignored) {
        }
    }

    private BookingResponse toResponse(Booking booking) {
        List<String> seatNumbers = booking.getSeats().stream()
                .map(BookingSeat::getSeatNumber)
                .sorted()
                .toList();
        return new BookingResponse(
                booking.getId(),
                booking.getUserId(),
                booking.getShowId(),
                booking.getStatus().name(),
                booking.getTotalAmount(),
                seatNumbers,
                booking.getCreatedAt(),
                booking.getExpiresAt()
        );
    }
}
