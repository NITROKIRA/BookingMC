package com.ticketbooking.catalogservice.controller;

import com.ticketbooking.catalogservice.dto.ShowResponse;
import com.ticketbooking.catalogservice.entity.*;
import com.ticketbooking.catalogservice.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping("/movies")
    public List<Movie> movies() { return catalogService.getMovies(); }

    @GetMapping("/movies/{id}")
    public Movie movie(@PathVariable Long id) { return catalogService.getMovie(id); }

    @GetMapping("/venues")
    public List<Venue> venues(@RequestParam(required = false) String city) {
        return catalogService.getVenues(city);
    }

    @GetMapping("/shows")
    public List<ShowResponse> shows(@RequestParam Long movieId,
                                    @RequestParam(required = false) String city) {
        return catalogService.getShows(movieId, city);
    }

    @GetMapping("/shows/{id}")
    public ShowResponse show(@PathVariable Long id) { return catalogService.getShow(id); }
}
