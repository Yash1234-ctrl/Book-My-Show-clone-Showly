package com.showly.dto;

import com.showly.model.Movie;
import com.showly.model.Show;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

public record ShowDetailResponse(
        String id,
        String movieId,
        String movieTitle,
        String posterUrl,
        Movie.Status movieStatus,
        LocalDate releaseDate,
        String theatreId,
        String theatreName,
        String city,
        String screenName,
        Instant startTime,
        Map<String, BigDecimal> priceByTier) {

    public static ShowDetailResponse from(Show show, Movie movie, String theatreName, String city) {
        return new ShowDetailResponse(show.getId(), movie.getId(), movie.getTitle(), movie.getPosterUrl(),
                movie.getStatus(), movie.getReleaseDate(), show.getTheatreId(), theatreName, city,
                show.getScreenName(), show.getStartTime(), show.getPriceByTier());
    }
}
