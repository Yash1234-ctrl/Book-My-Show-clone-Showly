package com.showly.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("movies")
public class Movie {

    @Id
    private String id;

    private String title;

    private String language;

    private String genre;

    private int durationMins;

    private String posterUrl;

    private String description;

    private Integer releaseYear;

    private LocalDate releaseDate;

    private Status status;

    public Movie(String id, String title, String language, String genre, int durationMins,
                 String posterUrl, String description) {
        this(id, title, language, genre, durationMins, posterUrl, description,
                null, null, null);
    }

    public Movie(String id, String title, String language, String genre, int durationMins,
                 String posterUrl, String description, Integer releaseYear) {
        this(id, title, language, genre, durationMins, posterUrl, description,
                releaseYear, releaseYear == null ? null : LocalDate.of(releaseYear, 1, 1),
                Status.NOW_SHOWING);
    }

    public enum Status {
        NOW_SHOWING,
        COMING_SOON
    }
}
