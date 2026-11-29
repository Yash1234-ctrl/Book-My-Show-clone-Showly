package com.showly.service;

import com.showly.dto.AdminMovieRequest;
import com.showly.dto.AdminShowRequest;
import com.showly.dto.AdminStatsResponse;
import com.showly.dto.AdminTheatreRequest;
import com.showly.dto.PosterOverrideRequest;
import com.showly.dto.MovieResponse;
import com.showly.dto.ShowResponse;
import com.showly.dto.TheatreResponse;
import com.showly.exception.ResourceNotFoundException;
import com.showly.exception.BusinessConflictException;
import com.showly.model.Booking;
import com.showly.model.Movie;
import com.showly.model.Show;
import com.showly.model.ShowSeat;
import com.showly.model.Theatre;
import com.showly.repository.BookingRepository;
import com.showly.repository.MovieRepository;
import com.showly.repository.ShowRepository;
import com.showly.repository.ShowSeatRepository;
import com.showly.repository.TheatreRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminCatalogService {

    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final BookingRepository bookingRepository;
    private final MongoTemplate mongoTemplate;

    public List<MovieResponse> getMovies() {
        return movieRepository.findAll().stream().map(MovieResponse::from).toList();
    }

    public MovieResponse createMovie(AdminMovieRequest request) {
        return MovieResponse.from(movieRepository.save(toMovie(null, request)));
    }

    public MovieResponse updateMovie(String id, AdminMovieRequest request) {
        movieRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Movie", id));
        return MovieResponse.from(movieRepository.save(toMovie(id, request)));
    }

    public MovieResponse updatePoster(String id, PosterOverrideRequest request) {
        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movie", id));
        if (!PosterService.isValidPosterUrl(request.posterUrl())) {
            throw new IllegalArgumentException("Poster URL must be a valid HTTP or HTTPS URL");
        }
        movie.setPosterUrl(request.posterUrl().trim());
        return MovieResponse.from(movieRepository.save(movie));
    }

    public void deleteMovie(String id) {
        if (!movieRepository.existsById(id)) {
            throw new ResourceNotFoundException("Movie", id);
        }
        if (showRepository.existsByMovieId(id)) {
            throw new BusinessConflictException("A movie with scheduled shows cannot be deleted");
        }
        movieRepository.deleteById(id);
    }

    public List<TheatreResponse> getTheatres() {
        return theatreRepository.findAll().stream().map(TheatreResponse::from).toList();
    }

    public TheatreResponse createTheatre(AdminTheatreRequest request) {
        validateLayout(request);
        return TheatreResponse.from(theatreRepository.save(toTheatre(null, request)));
    }

    public TheatreResponse updateTheatre(String id, AdminTheatreRequest request) {
        Theatre existing = theatreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Theatre", id));
        validateLayout(request);
        Theatre updated = toTheatre(id, request);
        if (showRepository.existsByTheatreId(id) && !existing.getScreens().equals(updated.getScreens())) {
            throw new BusinessConflictException("A theatre's screen layout cannot change while it has shows");
        }
        return TheatreResponse.from(theatreRepository.save(updated));
    }

    public void deleteTheatre(String id) {
        if (!theatreRepository.existsById(id)) {
            throw new ResourceNotFoundException("Theatre", id);
        }
        if (showRepository.existsByTheatreId(id)) {
            throw new BusinessConflictException("A theatre with scheduled shows cannot be deleted");
        }
        theatreRepository.deleteById(id);
    }

    public List<ShowResponse> getShows() {
        return showRepository.findAll().stream().map(this::toShowResponse).toList();
    }

    public ShowResponse createShow(AdminShowRequest request) {
        Movie movie = movieRepository.findById(request.movieId())
                .orElseThrow(() -> new ResourceNotFoundException("Movie", request.movieId()));
        Theatre theatre = theatreRepository.findById(request.theatreId())
                .orElseThrow(() -> new ResourceNotFoundException("Theatre", request.theatreId()));
        Theatre.Screen screen = findScreen(theatre, request.screenName());
        validatePrices(screen.getSeatLayout(), request.priceByTier());
        Show show = showRepository.save(new Show(null, movie.getId(), theatre.getId(),
                screen.getName(), request.startTime(), request.priceByTier()));
        try {
            showSeatRepository.saveAll(createSeats(show, screen.getSeatLayout()));
        } catch (RuntimeException exception) {
            showRepository.deleteById(show.getId());
            throw exception;
        }
        log.info("Created show {} with seats for theatre {}", show.getId(), theatre.getId());
        return ShowResponse.from(show, theatre.getName(), theatre.getCity());
    }

    public ShowResponse updateShow(String id, AdminShowRequest request) {
        Show existing = showRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Show", id));
        if (!existing.getTheatreId().equals(request.theatreId())
                || !existing.getScreenName().equals(request.screenName())) {
            throw new IllegalArgumentException("A show's theatre and screen cannot be changed after creation");
        }
        Movie movie = movieRepository.findById(request.movieId())
                .orElseThrow(() -> new ResourceNotFoundException("Movie", request.movieId()));
        Theatre theatre = theatreRepository.findById(existing.getTheatreId())
                .orElseThrow(() -> new ResourceNotFoundException("Theatre", existing.getTheatreId()));
        Theatre.Screen screen = findScreen(theatre, existing.getScreenName());
        validatePrices(screen.getSeatLayout(), request.priceByTier());
        existing.setMovieId(movie.getId());
        existing.setStartTime(request.startTime());
        existing.setPriceByTier(request.priceByTier());
        return ShowResponse.from(showRepository.save(existing), theatre.getName(), theatre.getCity());
    }

    public void deleteShow(String id) {
        if (!showRepository.existsById(id)) {
            throw new ResourceNotFoundException("Show", id);
        }
        if (showSeatRepository.countByShowIdAndStatus(id, ShowSeat.Status.BOOKED) > 0) {
            throw new BusinessConflictException("A show with booked seats cannot be deleted");
        }
        Query seats = Query.query(Criteria.where("showId").is(id));
        mongoTemplate.remove(seats, ShowSeat.class);
        showRepository.deleteById(id);
    }

    public AdminStatsResponse getStats() {
        List<AdminStatsResponse.ShowOccupancy> occupancy = showRepository.findAll().stream()
                .map(show -> {
                    long totalSeats = showSeatRepository.countByShowId(show.getId());
                    long bookedSeats = showSeatRepository.countByShowIdAndStatus(
                            show.getId(), ShowSeat.Status.BOOKED);
                    double percent = totalSeats == 0 ? 0 : bookedSeats * 100.0 / totalSeats;
                    return new AdminStatsResponse.ShowOccupancy(show.getId(), show.getMovieId(),
                            show.getTheatreId(), bookedSeats, totalSeats, percent);
                }).toList();
        List<Booking> confirmed = bookingRepository.findByStatus(Booking.Status.CONFIRMED);
        long ticketsSold = confirmed.stream().mapToLong(booking -> booking.getSeats().size()).sum();
        BigDecimal revenue = confirmed.stream().map(Booking::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new AdminStatsResponse(ticketsSold, revenue, occupancy);
    }

    private Movie toMovie(String id, AdminMovieRequest request) {
        String posterUrl = request.posterUrl();
        if (posterUrl != null && !posterUrl.isBlank()) {
            if (!PosterService.isValidPosterUrl(posterUrl)) {
                throw new IllegalArgumentException("Poster URL must be a valid HTTP or HTTPS URL");
            }
            posterUrl = posterUrl.trim();
        } else {
            posterUrl = "";
        }
        return new Movie(id, request.title().trim(), request.language().trim(),
                request.genre().trim(), request.durationMins(), posterUrl,
                request.description(), request.releaseYear());
    }

    private Theatre toTheatre(String id, AdminTheatreRequest request) {
        List<Theatre.Screen> screens = request.screens().stream()
                .map(screen -> new Theatre.Screen(screen.name().trim(),
                        new Theatre.SeatLayout(screen.seatLayout().rows(),
                                screen.seatLayout().seatsPerRow(),
                                screen.seatLayout().tiers().stream()
                                        .map(tier -> new Theatre.RowTier(tier.rowStart().trim(),
                                                tier.rowEnd().trim(), tier.tier().trim()))
                                        .toList())))
                .toList();
        Set<String> names = screens.stream().map(Theatre.Screen::getName).collect(Collectors.toSet());
        if (names.size() != screens.size()) {
            throw new IllegalArgumentException("Screen names must be unique within a theatre");
        }
        return new Theatre(id, request.name().trim(), request.city().trim(), screens);
    }

    private void validateLayout(AdminTheatreRequest request) {
        for (AdminTheatreRequest.ScreenRequest screen : request.screens()) {
            int rows = screen.seatLayout().rows();
            int[] coveredRows = new int[rows];
            for (AdminTheatreRequest.TierRequest tier : screen.seatLayout().tiers()) {
                if (!tier.rowStart().matches("^[A-Z]$") || !tier.rowEnd().matches("^[A-Z]$")
                        || tier.rowStart().compareTo(tier.rowEnd()) > 0) {
                    throw new IllegalArgumentException("Seat tier row ranges must be single letters in ascending order");
                }
                int start = tier.rowStart().charAt(0) - 'A';
                int end = tier.rowEnd().charAt(0) - 'A';
                if (end >= rows) {
                    throw new IllegalArgumentException("Seat tier range exceeds the configured row count");
                }
                for (int row = start; row <= end; row++) {
                    if (++coveredRows[row] > 1) {
                        throw new IllegalArgumentException("Seat tier row ranges cannot overlap");
                    }
                }
            }
            for (int row = 0; row < rows; row++) {
                if (coveredRows[row] != 1) {
                    throw new IllegalArgumentException("Every seat row must belong to exactly one tier");
                }
            }
        }
    }

    private Theatre.Screen findScreen(Theatre theatre, String screenName) {
        return theatre.getScreens().stream().filter(screen -> screen.getName().equals(screenName))
                .findFirst().orElseThrow(() -> new IllegalArgumentException(
                        "Screen does not belong to theatre: " + screenName));
    }

    private void validatePrices(Theatre.SeatLayout layout, Map<String, BigDecimal> prices) {
        Set<String> tiers = layout.getTiers().stream().map(Theatre.RowTier::getTier)
                .collect(Collectors.toSet());
        if (!prices.keySet().equals(tiers)) {
            throw new IllegalArgumentException("Prices must be configured for each theatre seat tier: " + tiers);
        }
    }

    private List<ShowSeat> createSeats(Show show, Theatre.SeatLayout layout) {
        List<ShowSeat> seats = new ArrayList<>();
        for (int row = 0; row < layout.getRows(); row++) {
            String rowLabel = String.valueOf((char) ('A' + row));
            String tier = layout.getTiers().stream()
                    .filter(rowTier -> rowLabel.compareTo(rowTier.getRowStart()) >= 0
                            && rowLabel.compareTo(rowTier.getRowEnd()) <= 0)
                    .map(Theatre.RowTier::getTier).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "No seat tier configured for row " + rowLabel));
            for (int seatNumber = 1; seatNumber <= layout.getSeatsPerRow(); seatNumber++) {
                seats.add(new ShowSeat(null, show.getId(), rowLabel + seatNumber, tier,
                        ShowSeat.Status.AVAILABLE, null, null));
            }
        }
        return seats;
    }

    private ShowResponse toShowResponse(Show show) {
        Theatre theatre = theatreRepository.findById(show.getTheatreId())
                .orElseThrow(() -> new ResourceNotFoundException("Theatre", show.getTheatreId()));
        return ShowResponse.from(show, theatre.getName(), theatre.getCity());
    }
}
