package com.showly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.showly.exception.ResourceNotFoundException;
import com.showly.model.Movie;
import com.showly.model.Show;
import com.showly.model.Theatre;
import com.showly.repository.MovieRepository;
import com.showly.repository.ShowRepository;
import com.showly.repository.TheatreRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class MovieServiceTest {

    private MovieRepository movies;
    private ShowRepository shows;
    private TheatreRepository theatres;
    private MovieService service;

    @BeforeEach
    void setUp() {
        movies = mock(MovieRepository.class);
        shows = mock(ShowRepository.class);
        theatres = mock(TheatreRepository.class);
        service = new MovieService(movies, shows, theatres);
    }

    @Test
    void browseReturnsPagedMovieDtos() {
        Movie movie = new Movie("movie-1", "Neon City", "English", "Sci-Fi",
                120, "/poster.jpg", "A city story", 2025);
        when(movies.search("Neon", "English",
                PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "title"))))
                .thenReturn(new PageImpl<>(List.of(movie),
                        PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "title")), 1));

        var result = service.browse("Neon", "English", 0, 10);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).id()).isEqualTo("movie-1");
        assertThat(result.totalElements()).isEqualTo(1);
    }

    @Test
    void getMovieRejectsUnknownId() {
        when(movies.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMovie("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void movieShowsIncludeTheatreDetailsWithoutReturningEntities() {
        Show show = new Show("show-1", "movie-1", "theatre-1", "Screen 1",
                Instant.parse("2026-12-01T18:00:00Z"), Map.of("Silver", new BigDecimal("180")));
        when(movies.existsById("movie-1")).thenReturn(true);
        when(shows.findByMovieIdOrderByStartTimeAsc("movie-1")).thenReturn(List.of(show));
        when(theatres.findById("theatre-1")).thenReturn(Optional.of(
                new Theatre("theatre-1", "Central", "Mumbai", List.of())));

        var result = service.getMovieShows("movie-1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).theatreName()).isEqualTo("Central");
        verify(theatres).findById("theatre-1");
    }
}
