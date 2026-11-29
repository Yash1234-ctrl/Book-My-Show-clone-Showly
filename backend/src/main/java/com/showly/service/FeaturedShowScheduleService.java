package com.showly.service;

import com.showly.model.Movie;
import com.showly.model.Show;
import com.showly.model.ShowSeat;
import com.showly.model.Theatre;
import com.showly.repository.ShowRepository;
import com.showly.repository.ShowSeatRepository;
import com.showly.repository.TheatreRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeaturedShowScheduleService {

    private static final ZoneId SHOW_ZONE = ZoneId.of("Asia/Kolkata");
    private static final List<LocalTime> SHOW_TIMES = List.of(
            LocalTime.of(10, 15), LocalTime.of(13, 30), LocalTime.of(16, 45),
            LocalTime.of(19, 30), LocalTime.of(22, 30));
    private static final List<TheatreSpec> THEATRES = List.of(
            new TheatreSpec("PVR Phoenix Marketcity", "Pune"),
            new TheatreSpec("INOX Bund Garden", "Pune"),
            new TheatreSpec("Cinepolis Westend Mall", "Pune"));
    private static final Map<String, BigDecimal> PRICES = Map.of(
            "Silver", new BigDecimal("150.00"),
            "Gold", new BigDecimal("250.00"),
            "Premium", new BigDecimal("400.00"));

    private final TheatreRepository theatreRepository;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;

    public void ensureSchedules(List<Movie> movies) {
        List<Theatre> theatres = ensureTheatres();
        LocalDate today = LocalDate.now(SHOW_ZONE);
        Set<String> theatreIds = theatres.stream().map(Theatre::getId)
                .collect(java.util.stream.Collectors.toSet());
        List<Show> scheduledShows = new ArrayList<>();

        for (Movie movie : movies) {
            LocalDate firstDate = movie.getReleaseDate() == null || movie.getReleaseDate().isBefore(today)
                    ? today : movie.getReleaseDate();
            Instant scheduleStart = firstDate.atStartOfDay(SHOW_ZONE).toInstant();
            Instant scheduleEnd = firstDate.plusDays(7).atStartOfDay(SHOW_ZONE).toInstant();
            List<Show> existing = showRepository.findByMovieIdAndStartTimeBetween(
                    movie.getId(), scheduleStart, scheduleEnd);
            Map<String, Show> showsByKey = new HashMap<>();
            existing.stream().filter(show -> theatreIds.contains(show.getTheatreId()))
                    .forEach(show -> showsByKey.put(showKey(show.getTheatreId(), show.getStartTime()), show));
            List<Show> missingShows = new ArrayList<>();

            for (int day = 0; day < 7; day++) {
                LocalDate date = firstDate.plusDays(day);
                for (Theatre theatre : theatres) {
                    for (LocalTime showTime : SHOW_TIMES) {
                        Instant startTime = date.atTime(showTime).atZone(SHOW_ZONE).toInstant();
                        String key = showKey(theatre.getId(), startTime);
                        if (!showsByKey.containsKey(key)) {
                            missingShows.add(new Show(null, movie.getId(), theatre.getId(),
                                    "Screen 1", startTime, PRICES));
                        }
                    }
                }
            }
            showRepository.saveAll(missingShows).forEach(show ->
                    showsByKey.put(showKey(show.getTheatreId(), show.getStartTime()), show));
            scheduledShows.addAll(showsByKey.values());
        }

        ensureSeats(scheduledShows, theatres);
        log.info("Ensured seven days of movie schedules across {} Pune theatres", theatres.size());
    }

    private List<Theatre> ensureTheatres() {
        List<Theatre> theatres = new ArrayList<>();
        List<Theatre.Screen> screens = List.of(new Theatre.Screen("Screen 1", seatLayout()));
        for (TheatreSpec spec : THEATRES) {
            Theatre theatre = theatreRepository.findFirstByNameIgnoreCaseAndCityIgnoreCase(
                            spec.name(), spec.city())
                    .orElseGet(() -> theatreRepository.save(new Theatre(null, spec.name(),
                            spec.city(), screens)));
            if (!screens.equals(theatre.getScreens())) {
                theatre.setScreens(screens);
                theatre = theatreRepository.save(theatre);
            }
            theatres.add(theatre);
        }
        return theatres;
    }

    private void ensureSeats(List<Show> shows, List<Theatre> theatres) {
        if (shows.isEmpty()) {
            return;
        }
        List<String> showIds = shows.stream().map(Show::getId).toList();
        Map<String, Set<String>> existingSeatsByShow = new HashMap<>();
        showSeatRepository.findByShowIdIn(showIds).forEach(seat ->
                existingSeatsByShow.computeIfAbsent(seat.getShowId(), ignored -> new HashSet<>())
                        .add(seat.getSeatLabel()));
        Map<String, Theatre.SeatLayout> layoutsByTheatre = new HashMap<>();
        theatres.forEach(theatre -> layoutsByTheatre.put(theatre.getId(),
                theatre.getScreens().get(0).getSeatLayout()));

        List<ShowSeat> missingSeats = new ArrayList<>();
        for (Show show : shows) {
            Theatre.SeatLayout layout = layoutsByTheatre.get(show.getTheatreId());
            Set<String> existingLabels = existingSeatsByShow.getOrDefault(show.getId(), Set.of());
            for (int row = 0; row < layout.getRows(); row++) {
                String rowLabel = String.valueOf((char) ('A' + row));
                String tier = layout.getTiers().stream()
                        .filter(rowTier -> rowLabel.compareTo(rowTier.getRowStart()) >= 0
                                && rowLabel.compareTo(rowTier.getRowEnd()) <= 0)
                        .map(Theatre.RowTier::getTier)
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException("No tier configured for row " + rowLabel));
                for (int seatNumber = 1; seatNumber <= layout.getSeatsPerRow(); seatNumber++) {
                    String label = rowLabel + seatNumber;
                    if (!existingLabels.contains(label)) {
                        missingSeats.add(new ShowSeat(null, show.getId(), label, tier,
                                ShowSeat.Status.AVAILABLE, null, null));
                    }
                }
            }
        }
        for (int offset = 0; offset < missingSeats.size(); offset += 1000) {
            showSeatRepository.saveAll(missingSeats.subList(offset,
                    Math.min(offset + 1000, missingSeats.size())));
        }
    }

    private String showKey(String theatreId, Instant startTime) {
        return theatreId + "|" + startTime;
    }

    private Theatre.SeatLayout seatLayout() {
        return new Theatre.SeatLayout(8, 12, List.of(
                new Theatre.RowTier("A", "C", "Silver"),
                new Theatre.RowTier("D", "F", "Gold"),
                new Theatre.RowTier("G", "H", "Premium")));
    }

    private record TheatreSpec(String name, String city) { }
}
