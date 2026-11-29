package com.showly.controller;

import com.showly.dto.BookingResponse;
import com.showly.dto.HoldResponse;
import com.showly.dto.PaymentRequest;
import com.showly.dto.ReleaseResponse;
import com.showly.dto.SeatLabelsRequest;
import com.showly.security.ShowlyUserDetails;
import com.showly.service.SeatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SeatController {

    private final SeatService seatService;

    @PostMapping("/shows/{id}/hold")
    public HoldResponse hold(@PathVariable String id,
                             @Valid @RequestBody SeatLabelsRequest request,
                             @AuthenticationPrincipal ShowlyUserDetails user) {
        return seatService.hold(id, user.getId(), request.seatLabels());
    }

    @PostMapping("/shows/{id}/release")
    public ReleaseResponse release(@PathVariable String id,
                                   @Valid @RequestBody SeatLabelsRequest request,
                                   @AuthenticationPrincipal ShowlyUserDetails user) {
        return seatService.release(id, user.getId(), request.seatLabels());
    }

    @PostMapping("/payments/mock")
    public BookingResponse confirm(@Valid @RequestBody PaymentRequest request,
                                   @AuthenticationPrincipal ShowlyUserDetails user) {
        return seatService.confirm(user.getId(), request);
    }
}
