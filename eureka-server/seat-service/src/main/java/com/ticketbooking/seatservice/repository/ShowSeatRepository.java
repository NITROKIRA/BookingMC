package com.ticketbooking.seatservice.repository;

import com.ticketbooking.seatservice.entity.SeatStatus;
import com.ticketbooking.seatservice.entity.ShowSeat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {

    List<ShowSeat> findByShowId(Long showId);

    Optional<ShowSeat> findByShowIdAndSeatNumber(Long showId, String seatNumber);

    List<ShowSeat> findByShowIdAndSeatNumberIn(Long showId, Collection<String> seatNumbers);

    List<ShowSeat> findByStatusAndLockExpiresAtBefore(SeatStatus status, LocalDateTime expiresAt);
}
