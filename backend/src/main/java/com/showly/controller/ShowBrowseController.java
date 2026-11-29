package com.showly.controller;

import com.showly.dto.ShowSeatResponse;
import com.showly.dto.ShowDetailResponse;
import com.showly.service.ShowBrowseService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/shows")
@RequiredArgsConstructor
@Tag(name = "Shows", description = "Show seat availability")
public class ShowBrowseController {

    private final ShowBrowseService showBrowseService;

    @GetMapping("/{id}")
    @Operation(summary = "Get show and movie details")
    public ShowDetailResponse getShow(@PathVariable String id) {
        return showBrowseService.getShow(id);
    }

    @GetMapping("/{id}/seats")
    @Operation(summary = "Get seats and their availability for a show")
    public List<ShowSeatResponse> getSeats(@PathVariable String id) {
        return showBrowseService.getSeats(id);
    }
}
