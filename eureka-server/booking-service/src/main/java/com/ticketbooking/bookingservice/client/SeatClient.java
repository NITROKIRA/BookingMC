package com.ticketbooking.bookingservice.client;

import com.ticketbooking.bookingservice.dto.SeatConfirmRequest;
import com.ticketbooking.bookingservice.dto.SeatLockRequest;
import com.ticketbooking.bookingservice.dto.SeatReleaseRequest;
import com.ticketbooking.bookingservice.dto.SeatResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@FeignClient(name = "seat-service")
public interface SeatClient {

    @PostMapping("/api/seats/lock")
    List<SeatResponse> lock(@RequestBody SeatLockRequest request, @RequestHeader("X-User-Id") String userId);

    @PostMapping("/api/seats/confirm")
    void confirm(@RequestBody SeatConfirmRequest request, @RequestHeader("X-User-Id") String userId);

    @PostMapping("/api/seats/release")
    void release(@RequestBody SeatReleaseRequest request, @RequestHeader("X-User-Id") String userId);

    @GetMapping("/api/seats/shows/{showId}")
    List<SeatResponse> getSeats(@PathVariable("showId") Long showId);
}
