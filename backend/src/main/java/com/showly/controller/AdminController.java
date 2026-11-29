package com.showly.controller;

import com.showly.dto.AdminMovieRequest;
import com.showly.dto.AdminShowRequest;
import com.showly.dto.AdminStatsResponse;
import com.showly.dto.AdminTheatreRequest;
import com.showly.dto.MovieResponse;
import com.showly.dto.PosterOverrideRequest;
import com.showly.dto.ShowResponse;
import com.showly.dto.TheatreResponse;
import com.showly.service.AdminCatalogService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminCatalogService adminCatalogService;

    @GetMapping("/movies")
    public List<MovieResponse> getMovies() {
        return adminCatalogService.getMovies();
    }

    @PostMapping("/movies")
    @ResponseStatus(HttpStatus.CREATED)
    public MovieResponse createMovie(@Valid @RequestBody AdminMovieRequest request) {
        return adminCatalogService.createMovie(request);
    }

    @PutMapping("/movies/{id}")
    public MovieResponse updateMovie(@PathVariable String id,
                                     @Valid @RequestBody AdminMovieRequest request) {
        return adminCatalogService.updateMovie(id, request);
    }

    @PutMapping("/movies/{id}/poster")
    public MovieResponse updatePoster(@PathVariable String id,
                                      @Valid @RequestBody PosterOverrideRequest request) {
        return adminCatalogService.updatePoster(id, request);
    }

    @DeleteMapping("/movies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMovie(@PathVariable String id) {
        adminCatalogService.deleteMovie(id);
    }

    @GetMapping("/theatres")
    public List<TheatreResponse> getTheatres() {
        return adminCatalogService.getTheatres();
    }

    @PostMapping("/theatres")
    @ResponseStatus(HttpStatus.CREATED)
    public TheatreResponse createTheatre(@Valid @RequestBody AdminTheatreRequest request) {
        return adminCatalogService.createTheatre(request);
    }

    @PutMapping("/theatres/{id}")
    public TheatreResponse updateTheatre(@PathVariable String id,
                                 @Valid @RequestBody AdminTheatreRequest request) {
        return adminCatalogService.updateTheatre(id, request);
    }

    @DeleteMapping("/theatres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTheatre(@PathVariable String id) {
        adminCatalogService.deleteTheatre(id);
    }

    @GetMapping("/shows")
    public List<ShowResponse> getShows() {
        return adminCatalogService.getShows();
    }

    @PostMapping("/shows")
    @ResponseStatus(HttpStatus.CREATED)
    public ShowResponse createShow(@Valid @RequestBody AdminShowRequest request) {
        return adminCatalogService.createShow(request);
    }

    @PutMapping("/shows/{id}")
    public ShowResponse updateShow(@PathVariable String id,
                                   @Valid @RequestBody AdminShowRequest request) {
        return adminCatalogService.updateShow(id, request);
    }

    @DeleteMapping("/shows/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShow(@PathVariable String id) {
        adminCatalogService.deleteShow(id);
    }

    @GetMapping("/stats")
    public AdminStatsResponse getStats() {
        return adminCatalogService.getStats();
    }
}
