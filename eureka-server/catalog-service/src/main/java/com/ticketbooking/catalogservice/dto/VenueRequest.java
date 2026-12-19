package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.NotBlank;

public record VenueRequest(@NotBlank String name, @NotBlank String city, @NotBlank String address) {}
