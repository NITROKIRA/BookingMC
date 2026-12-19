package com.ticketbooking.catalogservice.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "movies")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Movie {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private String description;
    private String language;
    private String genre;
    @Column(name = "duration_minutes")
    private Integer durationMinutes;
    @Column(name = "release_date")
    private LocalDate releaseDate;
}
