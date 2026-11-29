package com.showly.controller;

import com.showly.dto.MoviePageResponse;
import com.showly.dto.MovieResponse;
import com.showly.dto.ShowResponse;
import com.showly.service.MovieService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
@Tag(name = "Movies", description = "Browse movies and their upcoming shows")
public class MovieController {

    private final MovieService movieService;

    @GetMapping
    @Operation(summary = "Browse movies", description = "Search movie titles and filter by language")
    public MoviePageResponse browse(
            @RequestParam(required = false) @Size(max = 200) String title,
            @RequestParam(required = false) @Size(max = 80) String language,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return movieService.browse(title, language, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a movie by ID")
    public MovieResponse getMovie(@PathVariable String id) {
        return movieService.getMovie(id);
    }

    @GetMapping("/{id}/shows")
    @Operation(summary = "List showtimes for a movie")
    public List<ShowResponse> getShows(@PathVariable String id) {
        return movieService.getMovieShows(id);
    }
}
