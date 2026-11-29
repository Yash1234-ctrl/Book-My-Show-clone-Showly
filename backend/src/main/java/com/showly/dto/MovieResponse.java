package com.showly.dto;

import com.showly.model.Movie;
import java.time.LocalDate;

public record MovieResponse(String id, String title, String language, String genre,
                             int durationMins, String posterUrl, String description,
                             Integer releaseYear, LocalDate releaseDate,
                             Movie.Status status) {

    public static MovieResponse from(Movie movie) {
        return new MovieResponse(movie.getId(), movie.getTitle(), movie.getLanguage(),
                movie.getGenre(), movie.getDurationMins(), movie.getPosterUrl(),
                movie.getDescription(), movie.getReleaseYear(), movie.getReleaseDate(),
                movie.getStatus());
    }
}
