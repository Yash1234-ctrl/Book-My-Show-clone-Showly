package com.showly.controller;

import com.showly.dto.BookingResponse;
import com.showly.security.ShowlyUserDetails;
import com.showly.service.BookingService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @GetMapping("/me")
    public List<BookingResponse> getBookings(@AuthenticationPrincipal ShowlyUserDetails user) {
        return bookingService.getBookings(user.getId());
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable String id,
                                  @AuthenticationPrincipal ShowlyUserDetails user) {
        return bookingService.cancel(id, user.getId());
    }
}
