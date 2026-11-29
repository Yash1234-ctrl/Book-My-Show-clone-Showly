package com.showly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.showly.model.Movie;
import com.showly.model.Show;
import com.showly.model.ShowSeat;
import com.showly.model.Theatre;
import com.showly.repository.ShowRepository;
import com.showly.repository.ShowSeatRepository;
import com.showly.repository.TheatreRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FeaturedShowScheduleServiceTest {

    @Test
    void createsSevenDaysOfShowsAndSeatsAcrossThreePuneTheatres() {
        TheatreRepository theatres = org.mockito.Mockito.mock(TheatreRepository.class);
        ShowRepository shows = org.mockito.Mockito.mock(ShowRepository.class);
        ShowSeatRepository seats = org.mockito.Mockito.mock(ShowSeatRepository.class);
        List<Theatre> savedTheatres = new ArrayList<>();
        List<Show> savedShows = new ArrayList<>();
        List<ShowSeat> savedSeats = new ArrayList<>();
        int[] nextShowId = {0};

        when(theatres.findFirstByNameIgnoreCaseAndCityIgnoreCase(any(), any()))
                .thenAnswer(invocation -> savedTheatres.stream()
                        .filter(theatre -> theatre.getName().equalsIgnoreCase(invocation.getArgument(0))
                                && theatre.getCity().equalsIgnoreCase(invocation.getArgument(1)))
                        .findFirst());
        when(theatres.save(any(Theatre.class))).thenAnswer(invocation -> {
            Theatre theatre = invocation.getArgument(0);
            if (theatre.getId() == null) {
                theatre.setId("theatre-" + (savedTheatres.size() + 1));
                savedTheatres.add(theatre);
            }
            return theatre;
        });
        when(shows.findByMovieIdAndStartTimeBetween(any(), any(), any()))
                .thenAnswer(invocation -> savedShows.stream()
                        .filter(show -> show.getMovieId().equals(invocation.getArgument(0))
                                && !show.getStartTime().isBefore(invocation.getArgument(1))
                                && show.getStartTime().isBefore(invocation.getArgument(2)))
                        .toList());
        when(shows.saveAll(anyList())).thenAnswer(invocation -> {
            List<Show> batch = invocation.getArgument(0);
            batch.forEach(show -> show.setId("show-" + (++nextShowId[0])));
            savedShows.addAll(batch);
            return batch;
        });
        when(seats.findByShowIdIn(anyList())).thenAnswer(invocation -> {
            List<String> ids = invocation.getArgument(0);
            return savedSeats.stream().filter(seat -> ids.contains(seat.getShowId())).toList();
        });
        when(seats.saveAll(anyList())).thenAnswer(invocation -> {
            List<ShowSeat> batch = invocation.getArgument(0);
            savedSeats.addAll(batch);
            return batch;
        });

        Movie ramayana = movie("ramayana", LocalDate.of(2026, 11, 5));
        Movie avengers = movie("avengers", LocalDate.of(2026, 12, 18));
        avengers.setStatus(Movie.Status.COMING_SOON);
        Movie om = movie("om", LocalDate.of(2026, 11, 20));
        Movie deoolBand = movie("deool-band", LocalDate.of(2026, 5, 21));
        Movie arjunReddy = movie("arjun-reddy", LocalDate.of(2017, 8, 25));
        Movie kgf = movie("kgf", LocalDate.of(2018, 12, 21));
        List<Movie> catalog = List.of(ramayana, avengers, om, deoolBand, arjunReddy, kgf);
        FeaturedShowScheduleService service = new FeaturedShowScheduleService(theatres, shows, seats);
        service.ensureSchedules(catalog);
        Show occupiedShow = savedShows.get(0);
        ShowSeat bookedSeat = savedSeats.stream()
                .filter(seat -> seat.getShowId().equals(occupiedShow.getId())
                        && seat.getSeatLabel().equals("A1"))
                .findFirst().orElseThrow();
        bookedSeat.setStatus(ShowSeat.Status.BOOKED);
        service.ensureSchedules(catalog);

        assertThat(savedTheatres).hasSize(3)
                .allSatisfy(theatre -> {
                    assertThat(theatre.getCity()).isEqualTo("Pune");
                    assertThat(theatre.getScreens().get(0).getSeatLayout().getRows()).isEqualTo(8);
                    assertThat(theatre.getScreens().get(0).getSeatLayout().getSeatsPerRow()).isEqualTo(12);
                });
        assertThat(savedShows).hasSize(630);
        for (Movie movie : catalog) {
            assertThat(savedShows).filteredOn(show -> show.getMovieId().equals(movie.getId()))
                    .hasSize(105);
        }
        assertThat(savedShows).filteredOn(show -> show.getMovieId().equals("avengers"))
                .hasSize(105);
        LocalDate avengersFirstDate = LocalDate.now(ZoneId.of("Asia/Kolkata"))
                .isAfter(avengers.getReleaseDate())
                ? LocalDate.now(ZoneId.of("Asia/Kolkata")) : avengers.getReleaseDate();
        assertThat(savedShows).filteredOn(show -> show.getMovieId().equals("avengers"))
                .extracting(show -> show.getStartTime().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate())
                .contains(avengersFirstDate, avengersFirstDate.plusDays(6));
        assertThat(savedShows).filteredOn(show -> show.getMovieId().equals("avengers"))
                .extracting(show -> show.getStartTime().atZone(ZoneId.of("Asia/Kolkata")).toLocalTime())
                .contains(LocalTime.of(10, 15), LocalTime.of(13, 30), LocalTime.of(16, 45),
                        LocalTime.of(19, 30), LocalTime.of(22, 30));
        assertThat(savedShows.get(0).getPriceByTier())
                .containsEntry("Silver", new java.math.BigDecimal("150.00"))
                .containsEntry("Gold", new java.math.BigDecimal("250.00"))
                .containsEntry("Premium", new java.math.BigDecimal("400.00"));
        assertThat(savedSeats).hasSize(630 * 96);
        assertThat(savedSeats).contains(bookedSeat);
        assertThat(savedSeats).filteredOn(seat -> seat != bookedSeat)
                .extracting(ShowSeat::getStatus).containsOnly(ShowSeat.Status.AVAILABLE);
        verify(seats, times(61)).saveAll(anyList());
    }

    private Movie movie(String id, LocalDate releaseDate) {
        return new Movie(id, id, "English", "Drama", 120, "", "", 2026,
                releaseDate, Movie.Status.NOW_SHOWING);
    }

    private Theatre theatre(String id, String name) {
        Theatre.SeatLayout layout = new Theatre.SeatLayout(8, 12, List.of(
                new Theatre.RowTier("A", "C", "Silver"),
                new Theatre.RowTier("D", "F", "Gold"),
                new Theatre.RowTier("G", "H", "Premium")));
        return new Theatre(id, name, "Pune",
                List.of(new Theatre.Screen("Screen 1", layout)));
    }
}
