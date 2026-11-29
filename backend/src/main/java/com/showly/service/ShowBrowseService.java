package com.showly.service;

import com.showly.dto.ShowSeatResponse;
import com.showly.dto.ShowDetailResponse;
import com.showly.exception.ResourceNotFoundException;
import com.showly.repository.MovieRepository;
import com.showly.repository.ShowRepository;
import com.showly.repository.ShowSeatRepository;
import com.showly.repository.TheatreRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ShowBrowseService {

    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;

    public ShowDetailResponse getShow(String showId) {
        var show = showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show", showId));
        var movie = movieRepository.findById(show.getMovieId())
                .orElseThrow(() -> new ResourceNotFoundException("Movie", show.getMovieId()));
        var theatre = theatreRepository.findById(show.getTheatreId())
                .orElseThrow(() -> new ResourceNotFoundException("Theatre", show.getTheatreId()));
        return ShowDetailResponse.from(show, movie, theatre.getName(), theatre.getCity());
    }

    public List<ShowSeatResponse> getSeats(String showId) {
        var show = showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show", showId));
        return showSeatRepository.findByShowIdOrderBySeatLabelAsc(showId).stream()
                .map(seat -> ShowSeatResponse.from(seat, show.getPriceByTier().get(seat.getTier())))
                .toList();
    }
}
