package com.ticketbooking.catalogservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShowResponse(Long id, Long movieId, String movieTitle,
                           Long screenId, String screenName,
                           String venueName, String city,
                           LocalDateTime startTime, BigDecimal price,
                           Integer rowCount, Integer seatsPerRow) {}
