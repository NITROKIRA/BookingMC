package com.ticketbooking.catalogservice.service;

import com.ticketbooking.catalogservice.dto.*;
import com.ticketbooking.catalogservice.entity.*;
import com.ticketbooking.catalogservice.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {

    private final MovieRepository movieRepository;
    private final VenueRepository venueRepository;
    private final ScreenRepository screenRepository;
    private final ShowRepository showRepository;

    @Transactional
    public Movie createMovie(MovieRequest r) {
        return movieRepository.save(Movie.builder()
                .title(r.title()).description(r.description())
                .language(r.language()).genre(r.genre())
                .durationMinutes(r.durationMinutes()).releaseDate(r.releaseDate())
                .build());
    }

    public List<Movie> getMovies() {
        return movieRepository.findAll();
    }

    public Movie getMovie(Long id) {
        return movieRepository.findById(id).orElseThrow(() -> notFound("Movie", id));
    }

    @Transactional
    public Venue createVenue(VenueRequest r) {
        return venueRepository.save(Venue.builder()
                .name(r.name()).city(r.city()).address(r.address()).build());
    }

    public List<Venue> getVenues(String city) {
        return (city == null || city.isBlank())
                ? venueRepository.findAll()
                : venueRepository.findByCityIgnoreCase(city);
    }

    @Transactional
    public ScreenResponse createScreen(ScreenRequest r) {
        Venue venue = venueRepository.findById(r.venueId())
                .orElseThrow(() -> notFound("Venue", r.venueId()));
        Screen screen = screenRepository.save(Screen.builder()
                .venue(venue).name(r.name())
                .rowCount(r.rowCount()).seatsPerRow(r.seatsPerRow()).build());
        return new ScreenResponse(screen.getId(), venue.getId(), venue.getName(),
                screen.getName(), screen.getRowCount(), screen.getSeatsPerRow());
    }

    @Transactional
    public ShowResponse createShow(ShowRequest r) {
        Movie movie = movieRepository.findById(r.movieId())
                .orElseThrow(() -> notFound("Movie", r.movieId()));
        Screen screen = screenRepository.findById(r.screenId())
                .orElseThrow(() -> notFound("Screen", r.screenId()));

        if (showRepository.existsByScreenIdAndStartTime(r.screenId(), r.startTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A show already starts at that time on this screen");
        }
        Show show = showRepository.save(Show.builder()
                .movie(movie).screen(screen)
                .startTime(r.startTime()).price(r.price()).build());
        return toResponse(show);
    }

    public List<ShowResponse> getShows(Long movieId, String city) {
        LocalDateTime now = LocalDateTime.now();
        List<Show> shows = (city == null || city.isBlank())
                ? showRepository.findUpcomingByMovie(movieId, now)
                : showRepository.findUpcomingByMovieAndCity(movieId, city, now);
        return shows.stream().map(this::toResponse).toList();
    }

    public ShowResponse getShow(Long id) {
        return toResponse(showRepository.findById(id).orElseThrow(() -> notFound("Show", id)));
    }

    private ShowResponse toResponse(Show s) {
        Screen sc = s.getScreen();
        return new ShowResponse(s.getId(), s.getMovie().getId(), s.getMovie().getTitle(),
                sc.getId(), sc.getName(), sc.getVenue().getName(), sc.getVenue().getCity(),
                s.getStartTime(), s.getPrice(), sc.getRowCount(), sc.getSeatsPerRow());
    }

    private ResponseStatusException notFound(String what, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " " + id + " not found");
    }
}
