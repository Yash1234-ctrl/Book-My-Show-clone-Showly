package com.showly.dto;

import com.showly.model.Show;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record ShowResponse(String id, String movieId, String theatreId, String theatreName,
                           String city, String screenName, Instant startTime,
                           Map<String, BigDecimal> priceByTier) {

    public static ShowResponse from(Show show, String theatreName, String city) {
        return new ShowResponse(show.getId(), show.getMovieId(), show.getTheatreId(),
                theatreName, city, show.getScreenName(), show.getStartTime(), show.getPriceByTier());
    }
}
