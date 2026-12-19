package com.ticketbooking.catalogservice.repository;

import com.ticketbooking.catalogservice.entity.Movie;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovieRepository extends JpaRepository<Movie, Long> {}
