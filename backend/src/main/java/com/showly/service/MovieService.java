package com.showly.service;

import com.showly.dto.MoviePageResponse;
import com.showly.dto.MovieResponse;
import com.showly.dto.ShowResponse;
import com.showly.exception.ResourceNotFoundException;
import com.showly.model.Movie;
import com.showly.repository.MovieRepository;
import com.showly.repository.ShowRepository;
import com.showly.repository.TheatreRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MovieService {

    private final MovieRepository movieRepository;
    private final ShowRepository showRepository;
    private final TheatreRepository theatreRepository;

    public MoviePageResponse browse(String title, String language, int page, int size) {
        var movies = movieRepository.search(title, language,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "title")));
        return new MoviePageResponse(movies.getContent().stream().map(MovieResponse::from).toList(),
                movies.getNumber(), movies.getSize(), movies.getTotalElements(),
                movies.getTotalPages());
    }

    public MovieResponse getMovie(String id) {
        return MovieResponse.from(movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movie", id)));
    }

    public List<ShowResponse> getMovieShows(String movieId) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResourceNotFoundException("Movie", movieId);
        }
        return showRepository.findByMovieIdOrderByStartTimeAsc(movieId).stream()
                .map(show -> {
                    var theatre = theatreRepository.findById(show.getTheatreId())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Theatre", show.getTheatreId()));
                    return ShowResponse.from(show, theatre.getName(), theatre.getCity());
                })
                .toList();
    }
}
