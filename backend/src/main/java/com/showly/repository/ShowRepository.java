package com.showly.repository;

import java.util.List;
import java.time.Instant;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.showly.model.Show;

public interface ShowRepository extends MongoRepository<Show, String> {
    List<Show> findByMovieIdOrderByStartTimeAsc(String movieId);
    boolean existsByMovieId(String movieId);
    boolean existsByTheatreId(String theatreId);
    List<Show> findByMovieIdAndStartTimeBetween(String movieId, Instant start, Instant end);
}
