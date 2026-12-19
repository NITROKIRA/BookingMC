package com.ticketbooking.catalogservice.controller;

import com.ticketbooking.catalogservice.dto.*;
import com.ticketbooking.catalogservice.entity.*;
import com.ticketbooking.catalogservice.service.CatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/catalog/admin")
@RequiredArgsConstructor
public class AdminCatalogController {

    private final CatalogService catalogService;

    @PostMapping("/movies")
    @ResponseStatus(HttpStatus.CREATED)
    public Movie createMovie(@Valid @RequestBody MovieRequest req) {
        return catalogService.createMovie(req);
    }

    @PostMapping("/venues")
    @ResponseStatus(HttpStatus.CREATED)
    public Venue createVenue(@Valid @RequestBody VenueRequest req) {
        return catalogService.createVenue(req);
    }

    @PostMapping("/screens")
    @ResponseStatus(HttpStatus.CREATED)
    public ScreenResponse createScreen(@Valid @RequestBody ScreenRequest req) {
        return catalogService.createScreen(req);
    }

    @PostMapping("/shows")
    @ResponseStatus(HttpStatus.CREATED)
    public ShowResponse createShow(@Valid @RequestBody ShowRequest req) {
        return catalogService.createShow(req);
    }
}
