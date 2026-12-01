package com.MovieTicketBooking.App.Booking;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.*;

public class BookingDtos {
    public record HoldRequest(
            @NotNull UUID sessionId,
            @NotEmpty List<UUID>seatIds
    ){}
    public record BookingResponse(
            UUID id,
            String reference,
            String status,
            List<UUID>seats,
            UUID sessionId,
            long subTotal,
            long totalAmount,
            OffsetDateTime expireAt
    ){}
}
