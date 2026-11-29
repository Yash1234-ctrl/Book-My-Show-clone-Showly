package com.showly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.showly.dto.AdminShowRequest;
import com.showly.dto.PosterOverrideRequest;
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
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

class AdminCatalogServiceTest {

    private MovieRepository movies;
    private TheatreRepository theatres;
    private ShowRepository shows;
    private ShowSeatRepository seats;
    private BookingRepository bookings;
    private AdminCatalogService service;

    @BeforeEach
    void setUp() {
        movies = mock(MovieRepository.class);
        theatres = mock(TheatreRepository.class);
        shows = mock(ShowRepository.class);
        seats = mock(ShowSeatRepository.class);
        bookings = mock(BookingRepository.class);
        service = new AdminCatalogService(movies, theatres, shows, seats, bookings,
                mock(MongoTemplate.class));
    }

    @Test
    void creatingShowGeneratesSeatDocumentsFromTheScreenLayout() {
        Theatre theatre = new Theatre("theatre-1", "Central", "Mumbai",
                List.of(new Theatre.Screen("Screen 1", new Theatre.SeatLayout(2, 2, List.of(
                        new Theatre.RowTier("A", "A", "Silver"),
                        new Theatre.RowTier("B", "B", "Gold"))))));
        when(movies.findById("movie-1")).thenReturn(Optional.of(
                new Movie("movie-1", "Film", "English", "Drama", 100, "", "", 2024)));
        when(theatres.findById("theatre-1")).thenReturn(Optional.of(theatre));
        when(shows.save(any(Show.class))).thenAnswer(invocation -> {
            Show show = invocation.getArgument(0);
            show.setId("show-1");
            return show;
        });
        when(seats.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        AdminShowRequest request = new AdminShowRequest("movie-1", "theatre-1", "Screen 1",
                Instant.now().plusSeconds(3600),
                Map.of("Silver", new BigDecimal("180"), "Gold", new BigDecimal("260")));

        var response = service.createShow(request);

        assertThat(response.id()).isEqualTo("show-1");
        var captured = org.mockito.ArgumentCaptor.forClass(List.class);
        org.mockito.Mockito.verify(seats).saveAll(captured.capture());
        List<?> generated = captured.getValue();
        assertThat(generated).hasSize(4);
        assertThat(generated).allMatch(ShowSeat.class::isInstance);
        assertThat(((ShowSeat) generated.get(0)).getSeatLabel()).isEqualTo("A1");
        assertThat(((ShowSeat) generated.get(3)).getTier()).isEqualTo("Gold");
    }

    @Test
    void statsAggregateConfirmedBookingsAndSeatOccupancy() {
        when(shows.findAll()).thenReturn(List.of(
                new Show("show-1", "movie-1", "theatre-1", "Screen 1",
                        Instant.now(), Map.of())));
        when(seats.countByShowId("show-1")).thenReturn(10L);
        when(seats.countByShowIdAndStatus("show-1", ShowSeat.Status.BOOKED)).thenReturn(4L);
        when(bookings.findByStatus(Booking.Status.CONFIRMED)).thenReturn(List.of(
                new Booking("booking-1", "user-1", "show-1", List.of("A1", "A2"),
                        new BigDecimal("360"), Booking.Status.CONFIRMED, Instant.now(), "pay-1")));

        var stats = service.getStats();

        assertThat(stats.ticketsSold()).isEqualTo(2);
        assertThat(stats.revenue()).isEqualByComparingTo("360");
        assertThat(stats.shows().get(0).occupancyPercent()).isEqualTo(40.0);
    }

    @Test
    void posterOverrideValidatesUrlAndPersistsIt() {
        Movie movie = new Movie("movie-1", "Film", "English", "Drama", 100, "", "", 2024);
        when(movies.findById("movie-1")).thenReturn(Optional.of(movie));
        when(movies.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.updatePoster("movie-1",
                new PosterOverrideRequest("https://images.example/poster.jpg"));

        assertThat(response.posterUrl()).isEqualTo("https://images.example/poster.jpg");
        assertThatThrownBy(() -> service.updatePoster("movie-1",
                new PosterOverrideRequest("N/A")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
