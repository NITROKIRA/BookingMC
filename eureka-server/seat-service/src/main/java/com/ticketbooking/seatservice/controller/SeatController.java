package com.ticketbooking.seatservice.controller;

import com.ticketbooking.seatservice.dto.SeatConfirmRequest;
import com.ticketbooking.seatservice.dto.SeatGenerateRequest;
import com.ticketbooking.seatservice.dto.SeatLockRequest;
import com.ticketbooking.seatservice.dto.SeatReleaseRequest;
import com.ticketbooking.seatservice.dto.SeatResponse;
import com.ticketbooking.seatservice.service.SeatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/seats")
@RequiredArgsConstructor
public class SeatController {

    private final SeatService seatService;

    @PostMapping("/shows/{showId}/generate")
    public ResponseEntity<List<SeatResponse>> generateSeats(@PathVariable Long showId,
                                                            @Valid @RequestBody SeatGenerateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(seatService.generateSeats(showId, request));
    }

    @GetMapping("/shows/{showId}")
    public List<SeatResponse> getSeats(@PathVariable Long showId) {
        return seatService.getSeats(showId);
    }

    @PostMapping("/lock")
    public List<SeatResponse> lockSeats(@Valid @RequestBody SeatLockRequest request) {
        return seatService.lockSeats(request);
    }

    @PostMapping("/confirm")
    public ResponseEntity<Void> confirmSeats(@Valid @RequestBody SeatConfirmRequest request) {
        seatService.confirmSeats(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/release")
    public ResponseEntity<Void> releaseSeats(@Valid @RequestBody SeatReleaseRequest request) {
        seatService.releaseSeats(request);
        return ResponseEntity.noContent().build();
    }
}
