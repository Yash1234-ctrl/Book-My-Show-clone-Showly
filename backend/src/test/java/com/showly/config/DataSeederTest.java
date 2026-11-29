package com.showly.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.showly.model.Movie;
import com.showly.model.Show;
import com.showly.model.ShowSeat;
import com.showly.model.User;
import com.showly.repository.MovieRepository;
import com.showly.repository.ShowRepository;
import com.showly.repository.ShowSeatRepository;
import com.showly.repository.TheatreRepository;
import com.showly.repository.UserRepository;
import com.showly.service.FeaturedShowScheduleService;
import com.showly.service.PosterService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class DataSeederTest {

    @Test
    void skipsSeedWhenMongoWasUnavailableAtStartup() {
        UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
        MovieRepository movies = org.mockito.Mockito.mock(MovieRepository.class);
        TheatreRepository theatres = org.mockito.Mockito.mock(TheatreRepository.class);
        ShowRepository shows = org.mockito.Mockito.mock(ShowRepository.class);
        ShowSeatRepository seats = org.mockito.Mockito.mock(ShowSeatRepository.class);
        Environment environment = org.mockito.Mockito.mock(Environment.class);
        PosterService posterService = org.mockito.Mockito.mock(PosterService.class);
        FeaturedShowScheduleService schedules =
                org.mockito.Mockito.mock(FeaturedShowScheduleService.class);
        MongoConnectionLogger mongoConnectionLogger =
                org.mockito.Mockito.mock(MongoConnectionLogger.class);

        new DataSeeder(users, movies, theatres, shows, seats, environment, posterService, schedules,
                mongoConnectionLogger).run();

        org.mockito.Mockito.verifyNoInteractions(
                users, movies, theatres, shows, seats, posterService, schedules);
    }

    @Test
    void upsertsUsersAndSixLanguageCatalogWithManualPostersAndSchedules() {
        UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
        MovieRepository movies = org.mockito.Mockito.mock(MovieRepository.class);
        TheatreRepository theatres = org.mockito.Mockito.mock(TheatreRepository.class);
        ShowRepository shows = org.mockito.Mockito.mock(ShowRepository.class);
        ShowSeatRepository seats = org.mockito.Mockito.mock(ShowSeatRepository.class);
        Environment environment = org.mockito.Mockito.mock(Environment.class);
        PosterService posterService = org.mockito.Mockito.mock(PosterService.class);
        FeaturedShowScheduleService schedules =
                org.mockito.Mockito.mock(FeaturedShowScheduleService.class);
        MongoConnectionLogger mongoConnectionLogger =
                org.mockito.Mockito.mock(MongoConnectionLogger.class);
        List<Movie> savedMovies = new ArrayList<>();

        when(mongoConnectionLogger.wasAvailableAtStartup()).thenReturn(true);
        when(environment.getProperty("SHOWLY_SEED_ADMIN_PASSWORD")).thenReturn("admin-test-password");
        when(environment.getProperty("SHOWLY_SEED_USER_PASSWORD")).thenReturn("user-test-password");
        when(users.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(movies.findFirstByTitleIgnoreCaseAndLanguageIgnoreCase(any(), any()))
                .thenReturn(Optional.empty());
        when(movies.save(any(Movie.class))).thenAnswer(invocation -> {
            Movie movie = invocation.getArgument(0);
            savedMovies.add(movie);
            return movie;
        });
        when(movies.findAll()).thenAnswer(invocation -> List.copyOf(savedMovies));

        new DataSeeder(users, movies, theatres, shows, seats, environment, posterService, schedules,
                mongoConnectionLogger).run();

        var savedUsers = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users, org.mockito.Mockito.times(2)).save(savedUsers.capture());
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        assertThat(encoder.matches("admin-test-password",
                savedUsers.getAllValues().get(0).getPasswordHash())).isTrue();
        assertThat(encoder.matches("user-test-password",
                savedUsers.getAllValues().get(1).getPasswordHash())).isTrue();

        assertThat(savedMovies).hasSize(6)
                .extracting(Movie::getLanguage)
                .contains("Hindi", "English", "Tamil", "Telugu", "Marathi", "Kannada");
        assertThat(savedMovies).extracting(Movie::getStatus)
                .contains(Movie.Status.NOW_SHOWING, Movie.Status.COMING_SOON);
        assertThat(savedMovies).filteredOn(movie -> movie.getTitle().equals("Ramayana: Part 1"))
                .extracting(Movie::getPosterUrl).containsExactly("/poster/ramayana.jpg");
        assertThat(savedMovies).filteredOn(movie -> movie.getTitle().equals("Avengers: Doomsday"))
                .extracting(Movie::getPosterUrl).containsExactly("/poster/avengers-doomsday.jpg");
        assertThat(savedMovies).filteredOn(movie -> movie.getTitle().equals("O.M"))
                .extracting(Movie::getPosterUrl).containsExactly("/poster/om.jpg");
        verify(schedules).ensureSchedules(savedMovies);
        verify(posterService, never()).fetchPosterUrl(savedMovies.get(0));
        verify(posterService, never()).fetchPosterUrl(savedMovies.get(1));
        verify(posterService, never()).fetchPosterUrl(savedMovies.get(2));
    }

    @Test
    void deletesObsoleteDemoMoviesAndTheirShowsAndSeats() {
        UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
        MovieRepository movies = org.mockito.Mockito.mock(MovieRepository.class);
        TheatreRepository theatres = org.mockito.Mockito.mock(TheatreRepository.class);
        ShowRepository shows = org.mockito.Mockito.mock(ShowRepository.class);
        ShowSeatRepository seats = org.mockito.Mockito.mock(ShowSeatRepository.class);
        Environment environment = org.mockito.Mockito.mock(Environment.class);
        PosterService posterService = org.mockito.Mockito.mock(PosterService.class);
        FeaturedShowScheduleService schedules =
                org.mockito.Mockito.mock(FeaturedShowScheduleService.class);
        MongoConnectionLogger mongoConnectionLogger =
                org.mockito.Mockito.mock(MongoConnectionLogger.class);
        List<Movie> obsoleteMovies = List.of(
                new Movie("movie-telugu", "Deccan Dream", "Telugu",
                        "Old genre", 120, "", "Old description", 2026),
                new Movie("movie-marathi", "Aabhal: Under One Sky", "Marathi",
                        "Old genre", 120, "", "Old description", 2026),
                new Movie("movie-malayalam", "The Pepper Coast", "Malayalam",
                        "Old genre", 120, "", "Old description", 2026));
        List<Show> obsoleteShows = List.of(
                new Show("show-1", "movie-telugu", "theatre-1", "Screen 1",
                        java.time.Instant.now(), java.util.Map.of()),
                new Show("show-2", "movie-marathi", "theatre-1", "Screen 1",
                        java.time.Instant.now(), java.util.Map.of()),
                new Show("show-3", "movie-malayalam", "theatre-1", "Screen 1",
                        java.time.Instant.now(), java.util.Map.of()));
        List<ShowSeat> obsoleteSeats = List.of(
                new ShowSeat("seat-1", "show-1", "A1", "Silver",
                        ShowSeat.Status.AVAILABLE, null, null),
                new ShowSeat("seat-2", "show-2", "A1", "Silver",
                        ShowSeat.Status.AVAILABLE, null, null),
                new ShowSeat("seat-3", "show-3", "A1", "Silver",
                        ShowSeat.Status.AVAILABLE, null, null));
        when(mongoConnectionLogger.wasAvailableAtStartup()).thenReturn(true);
        when(users.findByEmailIgnoreCase(any())).thenReturn(Optional.of(
                new User("seed-user", "Seed user", "user@showly.local", "hash", User.Role.USER)));
        when(movies.findAllByTitleIgnoreCaseAndLanguageIgnoreCase(any(), any()))
                .thenAnswer(invocation -> obsoleteMovies.stream()
                        .filter(movie -> movie.getTitle().equalsIgnoreCase(invocation.getArgument(0))
                                && movie.getLanguage().equalsIgnoreCase(invocation.getArgument(1)))
                        .toList());
        when(movies.findFirstByTitleIgnoreCaseAndLanguageIgnoreCase(any(), any()))
                .thenReturn(Optional.empty());
        when(movies.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(movies.findAll()).thenReturn(List.of());
        when(shows.findByMovieIdOrderByStartTimeAsc(any()))
                .thenAnswer(invocation -> obsoleteShows.stream()
                        .filter(show -> show.getMovieId().equals(invocation.getArgument(0)))
                        .toList());
        when(seats.findByShowIdIn(any())).thenReturn(obsoleteSeats);

        new DataSeeder(users, movies, theatres, shows, seats, environment, posterService, schedules,
                mongoConnectionLogger).run();

        verify(seats).deleteAll(obsoleteSeats);
        verify(shows).deleteAll(obsoleteShows);
        verify(movies).deleteAll(obsoleteMovies);
        verify(users, never()).delete(any(User.class));
    }

    @Test
    void preservesExistingManualPosterAndBackfillsFeaturedLocalPoster() {
        UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
        MovieRepository movies = org.mockito.Mockito.mock(MovieRepository.class);
        TheatreRepository theatres = org.mockito.Mockito.mock(TheatreRepository.class);
        ShowRepository shows = org.mockito.Mockito.mock(ShowRepository.class);
        ShowSeatRepository seats = org.mockito.Mockito.mock(ShowSeatRepository.class);
        Environment environment = org.mockito.Mockito.mock(Environment.class);
        PosterService posterService = org.mockito.Mockito.mock(PosterService.class);
        FeaturedShowScheduleService schedules =
                org.mockito.Mockito.mock(FeaturedShowScheduleService.class);
        MongoConnectionLogger mongoConnectionLogger =
                org.mockito.Mockito.mock(MongoConnectionLogger.class);
        Movie blankFeatured = new Movie("movie-1", "Ramayana: Part 1", "Hindi",
                "Old genre", 120, "", "Old description", 2024);
        Movie manuallySet = new Movie("movie-2", "O.M", "Tamil",
                "Drama", 100, "https://manual.example/om.jpg", "Manual poster", 2026);
        List<Movie> savedMovies = new ArrayList<>();
        savedMovies.add(blankFeatured);
        savedMovies.add(manuallySet);

        when(users.findByEmailIgnoreCase(any())).thenReturn(Optional.of(
                new User("seed-user", "Seed user", "user@showly.local", "hash", User.Role.USER)));
        when(mongoConnectionLogger.wasAvailableAtStartup()).thenReturn(true);
        when(movies.findFirstByTitleIgnoreCaseAndLanguageIgnoreCase(any(), any()))
                .thenAnswer(invocation -> savedMovies.stream()
                        .filter(movie -> movie.getTitle().equalsIgnoreCase(invocation.getArgument(0))
                                && movie.getLanguage().equalsIgnoreCase(invocation.getArgument(1)))
                        .findFirst());
        when(movies.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(movies.findAll()).thenReturn(savedMovies);

        new DataSeeder(users, movies, theatres, shows, seats, environment, posterService, schedules,
                mongoConnectionLogger).run();

        assertThat(blankFeatured.getPosterUrl()).isEqualTo("/poster/ramayana.jpg");
        assertThat(blankFeatured.getReleaseDate()).isEqualTo(LocalDate.of(2026, 11, 5));
        assertThat(manuallySet.getPosterUrl()).isEqualTo("https://manual.example/om.jpg");
        verify(posterService, never()).fetchPosterUrl(blankFeatured);
        verify(posterService, never()).fetchPosterUrl(manuallySet);
    }

    @Test
    void reportsMissingSeedPasswordWhenCreatingAnAccount() {
        UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
        MovieRepository movies = org.mockito.Mockito.mock(MovieRepository.class);
        TheatreRepository theatres = org.mockito.Mockito.mock(TheatreRepository.class);
        ShowRepository shows = org.mockito.Mockito.mock(ShowRepository.class);
        ShowSeatRepository seats = org.mockito.Mockito.mock(ShowSeatRepository.class);
        Environment environment = org.mockito.Mockito.mock(Environment.class);
        PosterService posterService = org.mockito.Mockito.mock(PosterService.class);
        FeaturedShowScheduleService schedules =
                org.mockito.Mockito.mock(FeaturedShowScheduleService.class);
        MongoConnectionLogger mongoConnectionLogger =
                org.mockito.Mockito.mock(MongoConnectionLogger.class);
        when(mongoConnectionLogger.wasAvailableAtStartup()).thenReturn(true);
        when(users.findByEmailIgnoreCase("admin@showly.local")).thenReturn(Optional.empty());
        when(environment.getProperty("SHOWLY_SEED_ADMIN_PASSWORD")).thenReturn(null);

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                        new DataSeeder(users, movies, theatres, shows, seats, environment,
                                posterService, schedules, mongoConnectionLogger).run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SHOWLY_SEED_ADMIN_PASSWORD");
    }
}
