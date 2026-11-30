package com.MovieTicketBooking.App.Catalog;

import com.MovieTicketBooking.App.Common.CurrentTenant;
import com.MovieTicketBooking.App.Identity.TenantRepository;
import com.MovieTicketBooking.App.Inventory.InventoryService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.MovieTicketBooking.App.Catalog.SessionDtos.*;

@Service
public class SessionService {

    private final SessionRepository sessionRepo;
    private final OfferingRepository offeringRepo;
    private final ResourceRepository resourceRepo;
    private final TicketTypeRepository ticketRepo;
    private final SeatRepository seatRepo;
    private final TenantRepository tenants;
    private final InventoryService inventory;
    private final CurrentTenant currentTenant;

    public SessionService(SessionRepository sessionRepo, OfferingRepository offeringRepo,
                          ResourceRepository resourceRepo, TicketTypeRepository ticketRepo,
                          SeatRepository seatRepo, TenantRepository tenants,
                          InventoryService inventory, CurrentTenant currentTenant) {
        this.sessionRepo = sessionRepo;
        this.offeringRepo = offeringRepo;
        this.resourceRepo = resourceRepo;
        this.ticketRepo = ticketRepo;
        this.seatRepo = seatRepo;
        this.tenants = tenants;
        this.inventory = inventory;
        this.currentTenant = currentTenant;
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> list(UUID offeringId) {
        UUID tenantId = currentTenant.id();
        List<Sessions> sessions = offeringId == null
                ? sessionRepo.findByTenantIdOrderByStartsAtDesc(tenantId)
                : sessionRepo.findByTenantIdAndOfferingIdOrderByStartsAtDesc(tenantId, offeringId);
        return sessions.stream().map(s -> toResponse(s, ticketRepo.findBySessionId(s.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public SessionResponse get(UUID id) {
        Sessions s = find(id);
        return toResponse(s, ticketRepo.findBySessionId(id));
    }

    @Transactional
    public SessionResponse create(SessionRequest req) {
        UUID tenantId = currentTenant.id();

        Offerings offering = offeringRepo.findByIdAndTenantId(req.offeringId(), tenantId)
                .orElseThrow(() -> bad("Offering not found"));
        if (!offering.isActive()) {
            throw bad("This offering is switched off.");
        }

        boolean seated = req.seated() == null || req.seated();
        Resources resource = req.resourceId() == null ? null
                : resourceRepo.findByIdAndTenantId(req.resourceId(), tenantId)
                .orElseThrow(() -> bad("Bus/screen not found"));

        if (seated && (resource == null || resource.getLayout() == null)) {
            throw bad("A seated session needs a bus/screen that has a seat layout.");
        }
        if (!req.endsAt().isAfter(req.startsAt())) {
            throw bad("End time must be after start time.");
        }
        if (req.salesCloseAt() != null && req.salesCloseAt().isAfter(req.startsAt())) {
            throw bad("Ticket sales must close before the session starts.");
        }
        if (!seated && req.ticketTypes().stream().anyMatch(t -> t.capacity() == null)) {
            throw bad("Every ticket type needs a capacity when the session has no seat map.");
        }

        Sessions s = new Sessions();
        s.setTenant(tenants.getReferenceById(tenantId));
        s.setOffering(offering);
        s.setResource(resource);
        s.setStartsAt(req.startsAt());
        s.setEndsAt(req.endsAt());
        s.setSalesOpenAt(req.salesOpenAt());
        s.setSalesCloseAt(req.salesCloseAt());
        s.setSeated(seated);
        s.setStatus(SessionStatus.draft);
        s.setCancellationPolicy(req.cancellationPolicy() == null ? new ArrayList<>() : req.cancellationPolicy());

        try {
            s = sessionRepo.saveAndFlush(s);   // the database rejects overlapping times on one bus/screen
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This bus/screen is already scheduled during that time.");
        }

        Sessions saved = s;
        List<TicketTypes> types = ticketRepo.saveAll(req.ticketTypes().stream().map(i -> {
            TicketTypes t = new TicketTypes();
            t.setSession(saved);
            t.setName(i.name().trim());
            t.setSection(i.section());
            t.setBasePrice(i.basePrice());
            t.setTaxBPS(i.taxBps() == null ? 0 : i.taxBps());
            t.setCapacity(i.capacity());
            t.setMaxPerBooking(i.maxPerBooking() == null ? 10 : i.maxPerBooking());
            return t;
        }).toList());

        return toResponse(s, types);
    }

    /** Draft -> on sale. Creates one inventory row per seat, priced by ticket type. */
    @Transactional
    public SessionResponse publish(UUID id) {
        Sessions s = find(id);
        if (s.getStatus() != SessionStatus.draft) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft sessions can be published.");
        }
        if (!s.getStartsAt().isAfter(Instant.now())) {
            throw bad("This session has already started.");
        }

        List<TicketTypes> types = ticketRepo.findBySessionId(id);
        if (types.isEmpty()) {
            throw bad("Add at least one ticket type before publishing.");
        }

        int seatCount = 0;
        if (s.isSeated()) {
            Resources resource = s.getResource();
            if (resource == null || resource.getLayout() == null) {
                throw bad("This session has no seat layout.");
            }
            List<Seats> seats = seatRepo.findByLayoutId(resource.getLayout().getId());
            if (seats.isEmpty()) {
                throw bad("The seat layout has no seats.");
            }
            seatCount = seats.size();

            // Every seat must get a price: either a ticket type for its section or a catch-all type
            boolean hasCatchAll = types.stream().anyMatch(t -> t.getSection() == null);
            if (!hasCatchAll) {
                Set<String> priced = types.stream().map(TicketTypes::getSection).collect(Collectors.toSet());
                for (Seats seat : seats) {
                    if (!priced.contains(seat.getSection())) {
                        throw bad("No ticket type covers seats in section: "
                                + (seat.getSection() == null ? "(none)" : seat.getSection()));
                    }
                }
            }
        }

        s.setStatus(SessionStatus.on_sale);
        if (s.getSalesOpenAt() == null) {
            s.setSalesOpenAt(Instant.now());
        }
        sessionRepo.flush();

        if (s.isSeated()) {
            int created = inventory.generateInventory(id);
            if (created != seatCount) {
                throw new IllegalStateException("Expected " + seatCount + " seats but created " + created);
            }
        }
        return toResponse(s, types);
    }

    @Transactional
    public SessionResponse cancel(UUID id) {
        Sessions s = find(id);
        if (s.getStatus() == SessionStatus.cancelled || s.getStatus() == SessionStatus.completed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This session is already " + s.getStatus() + ".");
        }
        s.setStatus(SessionStatus.cancelled);   // frees the bus/screen time slot too
        // TODO when bookings exist: refund every confirmed booking for this session
        return toResponse(s, ticketRepo.findBySessionId(id));
    }

    @Transactional
    public void deleteDraft(UUID id) {
        Sessions s = find(id);
        if (s.getStatus() != SessionStatus.draft) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft sessions can be deleted. Cancel it instead.");
        }
        sessionRepo.delete(s);
        sessionRepo.flush();
    }

    // ---- helpers ----

    private Sessions find(UUID id) {
        return sessionRepo.findByIdAndTenantId(id, currentTenant.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private SessionResponse toResponse(Sessions s, List<TicketTypes> types) {
        Resources r = s.getResource();
        return new SessionResponse(s.getId(), s.getOffering().getId(), s.getOffering().getTitle(),
                r == null ? null : r.getId(), r == null ? null : r.getName(),
                s.getStartsAt(), s.getEndsAt(), s.getSalesOpenAt(), s.getSalesCloseAt(),
                s.getStatus(), s.isSeated(), s.getCancellationPolicy(),
                types.stream().map(TicketTypeView::from).toList());
    }
}