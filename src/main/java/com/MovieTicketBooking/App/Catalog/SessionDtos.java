package com.MovieTicketBooking.App.Catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SessionDtos {
    private SessionDtos() {}

    public record TicketTypeInput(@NotBlank String name, String section,
                                  @NotNull @PositiveOrZero Long basePrice,   // in paise: 85000 = Rs 850.00
                                  @PositiveOrZero Integer taxBps,
                                  @Positive Integer capacity,                // only for non-seated sessions
                                  @Positive Integer maxPerBooking) {}

    public record SessionRequest(@NotNull UUID offeringId, UUID resourceId,
                                 @NotNull @Future Instant startsAt, @NotNull Instant endsAt,
                                 Instant salesOpenAt, Instant salesCloseAt,
                                 Boolean seated,
                                 List<Map<String, Object>> cancellationPolicy,
                                 @NotEmpty @Valid List<TicketTypeInput> ticketTypes) {}

    public record TicketTypeView(UUID id, String name, String section, long basePrice,
                                 int taxBps, Integer capacity, int maxPerBooking) {
        static TicketTypeView from(TicketTypes t) {
            return new TicketTypeView(t.getId(), t.getName(), t.getSection(), t.getBasePrice(),
                    t.getTaxBPS(), t.getCapacity(), t.getMaxPerBooking());
        }
    }

    public record SessionResponse(UUID id, UUID offeringId, String offeringTitle,
                                  UUID resourceId, String resourceName,
                                  Instant startsAt, Instant endsAt,
                                  Instant salesOpenAt, Instant salesCloseAt,
                                  SessionStatus status, boolean seated,
                                  List<Map<String, Object>> cancellationPolicy,
                                  List<TicketTypeView> ticketTypes) {}
}