package com.ticketbooking.catalogservice.repository;

import com.ticketbooking.catalogservice.entity.Show;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ShowRepository extends JpaRepository<Show, Long> {

    boolean existsByScreenIdAndStartTime(Long screenId, LocalDateTime startTime);

    @Query("""
           select s from Show s
           join fetch s.movie
           join fetch s.screen sc
           join fetch sc.venue
           where s.movie.id = :movieId and s.startTime > :now
           order by s.startTime
           """)
    List<Show> findUpcomingByMovie(@Param("movieId") Long movieId,
                                   @Param("now") LocalDateTime now);

    @Query("""
           select s from Show s
           join fetch s.movie
           join fetch s.screen sc
           join fetch sc.venue v
           where s.movie.id = :movieId and s.startTime > :now
             and lower(v.city) = lower(:city)
           order by s.startTime
           """)
    List<Show> findUpcomingByMovieAndCity(@Param("movieId") Long movieId,
                                          @Param("city") String city,
                                          @Param("now") LocalDateTime now);
}
