package com.MovieTicketBooking.App.Booking;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/customer/bookings")
@RequiredArgsConstructor
public class BookingController {
    private final BookingService service;

    @PostMapping("/hold")
    public BookingDtos.BookingResponse hold(@AuthenticationPrincipal Jwt jwt,
                                            @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                            @Valid @RequestBody BookingDtos.HoldRequest req) {
        return service.hold(UUID.fromString(jwt.getSubject()),req,key);
    }
    @GetMapping("/{id}")
    public BookingDtos.BookingResponse get(@AuthenticationPrincipal Jwt jwt,
                                           @PathVariable("id") UUID bookingId) {
        return service.get(UUID.fromString(jwt.getSubject()), bookingId);
    }
}
