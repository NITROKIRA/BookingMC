package com.ticketbooking.catalogservice.dto;

public record ScreenResponse(Long id, Long venueId, String venueName,
                             String name, Integer rowCount, Integer seatsPerRow) {}
