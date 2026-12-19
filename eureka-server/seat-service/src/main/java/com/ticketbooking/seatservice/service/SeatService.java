package com.ticketbooking.seatservice.service;

import com.ticketbooking.seatservice.dto.SeatConfirmRequest;
import com.ticketbooking.seatservice.dto.SeatGenerateRequest;
import com.ticketbooking.seatservice.dto.SeatLockRequest;
import com.ticketbooking.seatservice.dto.SeatReleaseRequest;
import com.ticketbooking.seatservice.dto.SeatResponse;
import com.ticketbooking.seatservice.entity.SeatStatus;
import com.ticketbooking.seatservice.entity.ShowSeat;
import com.ticketbooking.seatservice.exception.SeatNotFoundException;
import com.ticketbooking.seatservice.exception.SeatUnavailableException;
import com.ticketbooking.seatservice.repository.ShowSeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SeatService {

    private final ShowSeatRepository showSeatRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisScript<String> seatLockScript;

    @Value("${app.seat.lock-ttl-seconds:600}")
    private long lockTtlSeconds;

    @Transactional
    public List<SeatResponse> generateSeats(Long showId, SeatGenerateRequest request) {
        Set<String> existing = showSeatRepository.findByShowId(showId).stream()
                .map(ShowSeat::getSeatNumber)
                .collect(Collectors.toSet());
        List<ShowSeat> seats = new ArrayList<>();
        for (int row = 0; row < request.rowCount(); row++) {
            String rowLabel = String.valueOf((char) ('A' + row));
            for (int number = 1; number <= request.seatsPerRow(); number++) {
                String seatNumber = rowLabel + number;
                if (existing.contains(seatNumber)) {
                    continue;
                }
                seats.add(ShowSeat.builder()
                        .showId(showId)
                        .seatNumber(seatNumber)
                        .status(SeatStatus.AVAILABLE)
                        .price(request.price())
                        .build());
            }
        }
        return showSeatRepository.saveAll(seats).stream().map(this::toResponse).toList();
    }

    public List<SeatResponse> getSeats(Long showId) {
        return showSeatRepository.findByShowId(showId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public List<SeatResponse> lockSeats(SeatLockRequest request) {
        List<String> seatNumbers = request.seatNumbers().stream().distinct().toList();
        List<ShowSeat> seats = findSeats(request.showId(), seatNumbers);
        if (seats.stream().anyMatch(seat -> seat.getStatus() != SeatStatus.AVAILABLE)) {
            throw unavailable("Seat is not available");
        }
        String result = stringRedisTemplate.execute(seatLockScript, seatKeys(request.showId(), seatNumbers),
                request.userId(), String.valueOf(lockTtlSeconds));
        if (!"OK".equals(result)) {
            throw unavailable("Seat is locked by another user");
        }
        LocalDateTime expiresAt = LocalDateTime.now().plusSeconds(lockTtlSeconds);
        for (ShowSeat seat : seats) {
            seat.setStatus(SeatStatus.LOCKED);
            seat.setLockedBy(request.userId());
            seat.setLockExpiresAt(expiresAt);
        }
        return showSeatRepository.saveAll(seats).stream().map(this::toResponse).toList();
    }

    @Transactional
    public void confirmSeats(SeatConfirmRequest request) {
        List<String> seatNumbers = request.seatNumbers().stream().distinct().toList();
        verifyOwnership(request.showId(), seatNumbers, request.userId());
        List<ShowSeat> seats = findSeats(request.showId(), seatNumbers);
        for (ShowSeat seat : seats) {
            seat.setStatus(SeatStatus.BOOKED);
            seat.setLockedBy(null);
            seat.setLockExpiresAt(null);
        }
        showSeatRepository.saveAll(seats);
        stringRedisTemplate.delete(seatKeys(request.showId(), seatNumbers));
    }

    @Transactional
    public void releaseSeats(SeatReleaseRequest request) {
        List<String> seatNumbers = request.seatNumbers().stream().distinct().toList();
        verifyOwnership(request.showId(), seatNumbers, request.userId());
        List<ShowSeat> seats = findSeats(request.showId(), seatNumbers);
        for (ShowSeat seat : seats) {
            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setLockedBy(null);
            seat.setLockExpiresAt(null);
        }
        showSeatRepository.saveAll(seats);
        stringRedisTemplate.delete(seatKeys(request.showId(), seatNumbers));
    }

    @Scheduled(fixedDelayString = "${app.seat.expiry-check-ms:60000}")
    @Transactional
    public void expireLocks() {
        List<ShowSeat> expired = showSeatRepository.findByStatusAndLockExpiresAtBefore(SeatStatus.LOCKED, LocalDateTime.now());
        for (ShowSeat seat : expired) {
            String key = seatKey(seat.getShowId(), seat.getSeatNumber());
            if (Objects.equals(seat.getLockedBy(), stringRedisTemplate.opsForValue().get(key))) {
                stringRedisTemplate.delete(key);
            }
            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setLockedBy(null);
            seat.setLockExpiresAt(null);
        }
        showSeatRepository.saveAll(expired);
    }

    private void verifyOwnership(Long showId, List<String> seatNumbers, String userId) {
        for (String key : seatKeys(showId, seatNumbers)) {
            String owner = stringRedisTemplate.opsForValue().get(key);
            if (!userId.equals(owner)) {
                throw unavailable("Seat lock is missing or held by another user");
            }
        }
    }

    private List<ShowSeat> findSeats(Long showId, List<String> seatNumbers) {
        List<ShowSeat> seats = showSeatRepository.findByShowIdAndSeatNumberIn(showId, seatNumbers);
        if (seats.size() != seatNumbers.size()) {
            Set<String> found = seats.stream().map(ShowSeat::getSeatNumber).collect(Collectors.toSet());
            String missing = seatNumbers.stream().filter(number -> !found.contains(number)).findFirst().orElse("unknown");
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Seat not found: " + missing,
                    new SeatNotFoundException(missing));
        }
        return seats;
    }

    private ResponseStatusException unavailable(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message, new SeatUnavailableException(message));
    }

    private List<String> seatKeys(Long showId, List<String> seatNumbers) {
        return seatNumbers.stream().map(number -> seatKey(showId, number)).toList();
    }

    private String seatKey(Long showId, String seatNumber) {
        return "seat:" + showId + ":" + seatNumber;
    }

    private SeatResponse toResponse(ShowSeat seat) {
        return new SeatResponse(seat.getId(), seat.getShowId(), seat.getSeatNumber(), seat.getStatus().name(),
                seat.getPrice(), seat.getLockedBy(), seat.getLockExpiresAt());
    }
}
