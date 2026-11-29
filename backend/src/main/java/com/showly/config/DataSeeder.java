package com.showly.config;

import com.mongodb.MongoException;
import com.showly.model.Movie;
import com.showly.model.Show;
import com.showly.model.User;
import com.showly.repository.MovieRepository;
import com.showly.repository.ShowRepository;
import com.showly.repository.ShowSeatRepository;
import com.showly.repository.TheatreRepository;
import com.showly.repository.UserRepository;
import com.showly.service.PosterService;
import com.showly.service.FeaturedShowScheduleService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final Environment environment;
    private final PosterService posterService;
    private final FeaturedShowScheduleService featuredShowScheduleService;
    private final MongoConnectionLogger mongoConnectionLogger;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public void run(String... args) {
        if (!mongoConnectionLogger.wasAvailableAtStartup()) {
            return;
        }
        try {
            ensureSeedUser("Showly Admin", "admin@showly.local", User.Role.ADMIN,
                    "SHOWLY_SEED_ADMIN_PASSWORD");
            ensureSeedUser("Showly User", "user@showly.local", User.Role.USER,
                    "SHOWLY_SEED_USER_PASSWORD");
            removeObsoleteDemoMovies();
            List<Movie> movies = ensureCatalogMovies();
            featuredShowScheduleService.ensureSchedules(movies);
            populateMissingPosters(movieRepository.findAll());
            log.info("Showly seed complete: users={}, movies={}, theatres={}, shows={}, show_seats={}",
                    userRepository.count(), movieRepository.count(), theatreRepository.count(),
                    showRepository.count(), showSeatRepository.count());
        } catch (DataAccessResourceFailureException | MongoException exception) {
            mongoConnectionLogger.reportConnectionFailure();
        }
    }

    private void ensureSeedUser(String name, String email, User.Role role, String passwordKey) {
        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            return;
        }
        String passwordHash = passwordEncoder.encode(requiredSeedPassword(passwordKey));
        userRepository.save(new User(null, name, email, passwordHash, role));
    }

    private List<Movie> ensureCatalogMovies() {
        return List.of(
                upsertMovie(new MovieSpec("Ramayana: Part 1", "Hindi", "Epic Fantasy", 165,
                        "/poster/ramayana.jpg",
                        "A young prince begins a journey shaped by duty, courage, and an ancient promise.",
                        LocalDate.of(2026, 11, 5))),
                upsertMovie(new MovieSpec("Avengers: Doomsday", "English", "Superhero", 155,
                        "/poster/avengers-doomsday.jpg",
                        "Heroes from across worlds unite as a new threat puts reality at risk.",
                        LocalDate.of(2026, 12, 18))),
                upsertMovie(new MovieSpec("O.M", "Tamil", "Science Fiction Thriller", 138,
                        "/poster/om.jpg",
                        "A quiet signal draws an observatory team into a mystery beyond the stars.",
                        LocalDate.of(2026, 11, 20))),
                upsertMovie(new MovieSpec("Deool Band 2", "Marathi", "Devotional Drama", 182,
                        "/poster/deulband 2.jpg",
                        "A farmer's faith is tested when his family faces hardship and he seeks answers from the divine.",
                        LocalDate.of(2026, 5, 21))),
                upsertMovie(new MovieSpec("Arjun Reddy", "Telugu", "Romantic Drama", 182,
                        "/poster/arjun reddy.jpg",
                        "A brilliant but volatile surgeon spirals after losing the love of his life.",
                        LocalDate.of(2017, 8, 25))),
                upsertMovie(new MovieSpec("KGF: Chapter 1", "Kannada", "Action Drama", 156,
                        "/poster/kgf.jpg",
                        "A young man rises through Mumbai's underworld to take on the gold mines of Kolar.",
                        LocalDate.of(2018, 12, 21))));
    }

    private void removeObsoleteDemoMovies() {
        List<LegacyMovieSpec> obsoleteSpecs = List.of(
                new LegacyMovieSpec("Deccan Dream", "Telugu"),
                new LegacyMovieSpec("Aabhal: Under One Sky", "Marathi"),
                new LegacyMovieSpec("The Pepper Coast", "Malayalam"));
        List<Movie> obsoleteMovies = new ArrayList<>();
        for (LegacyMovieSpec spec : obsoleteSpecs) {
            obsoleteMovies.addAll(movieRepository.findAllByTitleIgnoreCaseAndLanguageIgnoreCase(
                    spec.title(), spec.language()));
        }
        if (obsoleteMovies.isEmpty()) {
            return;
        }
        List<Show> obsoleteShows = obsoleteMovies.stream()
                .flatMap(movie -> showRepository.findByMovieIdOrderByStartTimeAsc(movie.getId()).stream())
                .toList();
        if (!obsoleteShows.isEmpty()) {
            List<String> showIds = obsoleteShows.stream().map(Show::getId).toList();
            showSeatRepository.deleteAll(showSeatRepository.findByShowIdIn(showIds));
            showRepository.deleteAll(obsoleteShows);
        }
        movieRepository.deleteAll(obsoleteMovies);
    }

    private Movie upsertMovie(MovieSpec spec) {
        Movie movie = movieRepository.findFirstByTitleIgnoreCaseAndLanguageIgnoreCase(
                spec.title(), spec.language()).orElseGet(Movie::new);
        movie.setTitle(spec.title());
        movie.setLanguage(spec.language());
        movie.setGenre(spec.genre());
        movie.setDurationMins(spec.durationMins());
        movie.setDescription(spec.description());
        movie.setReleaseYear(spec.releaseDate().getYear());
        movie.setReleaseDate(spec.releaseDate());
        movie.setStatus(spec.releaseDate().isAfter(LocalDate.now(ZoneId.of("Asia/Kolkata")))
                ? Movie.Status.COMING_SOON
                : Movie.Status.NOW_SHOWING);
        if (movie.getPosterUrl() == null || movie.getPosterUrl().isBlank()) {
            movie.setPosterUrl(spec.posterUrl());
        }
        Movie saved = movieRepository.save(movie);
        return saved == null ? movie : saved;
    }

    private void populateMissingPosters(List<Movie> movies) {
        for (Movie movie : movies) {
            if (movie.getPosterUrl() != null && !movie.getPosterUrl().isBlank()) {
                continue;
            }
            posterService.fetchPosterUrl(movie).ifPresent(posterUrl -> {
                movie.setPosterUrl(posterUrl);
                movieRepository.save(movie);
            });
        }
    }

    private String requiredSeedPassword(String key) {
        String password = environment.getProperty(key);
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(key + " must be configured before creating the seed account");
        }
        return password;
    }

    private record MovieSpec(String title, String language, String genre, int durationMins,
            String posterUrl, String description, LocalDate releaseDate) {
    }

    private record LegacyMovieSpec(String title, String language) {
    }
}