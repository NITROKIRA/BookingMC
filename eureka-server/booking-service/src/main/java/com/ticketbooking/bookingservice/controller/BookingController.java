package com.ticketbooking.bookingservice.controller;

import com.ticketbooking.bookingservice.dto.BookingRequest;
import com.ticketbooking.bookingservice.dto.BookingResponse;
import com.ticketbooking.bookingservice.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    public ResponseEntity<BookingResponse> create(@RequestHeader("X-User-Id") Long userId,
                                                  @Valid @RequestBody BookingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.create(userId, request));
    }

    @GetMapping("/{id}")
    public BookingResponse getById(@PathVariable Long id) {
        return bookingService.getById(id);
    }

    @GetMapping("/my")
    public List<BookingResponse> getMyBookings(@RequestHeader("X-User-Id") Long userId) {
        return bookingService.getMyBookings(userId);
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id, @RequestHeader("X-User-Id") Long userId) {
        return bookingService.cancel(id, userId);
    }
}
