package com.MovieTicketBooking.App.Catalog;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PublicDtos {
    private PublicDtos() {}

    public record CategoryView(String code, String name) {}

    public record SessionSummary(UUID sessionId, UUID offeringId, String title, String categoryCode,
                                 String posterUrl, String operatorName, String city,
                                 Instant startsAt, Instant endsAt, boolean seated,
                                 long availableSeats, Long minPrice) {}

    public record SessionDetail(UUID sessionId, UUID offeringId, String title, String description,
                                String categoryCode, String posterUrl, Map<String, Object> attributes,
                                String operatorName, String city,
                                Instant startsAt, Instant endsAt, boolean seated,
                                List<Map<String, Object>> cancellationPolicy,
                                List<OfferingDtos.StopView> stops,
                                List<SessionDtos.TicketTypeView> ticketTypes,
                                long availableSeats, Long minPrice) {}

    public record SeatMapSeat(UUID seatId, String label, String section, Integer rowNo, Integer colNo,
                              Map<String, Object> attributes, String status, long price) {}

    public record SeatMapResponse(UUID sessionId, Map<String, Object> layout, List<SeatMapSeat> seats) {}
}