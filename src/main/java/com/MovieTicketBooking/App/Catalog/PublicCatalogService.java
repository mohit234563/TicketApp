package com.MovieTicketBooking.App.Catalog;

import com.MovieTicketBooking.App.Identity.TenantStatus;
import com.MovieTicketBooking.App.Inventory.SeatStatus;
import com.MovieTicketBooking.App.Inventory.SessionSeatRepository;


import com.MovieTicketBooking.App.Catalog.PublicDtos.*;
import com.MovieTicketBooking.App.Inventory.SessionSeats;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PublicCatalogService {
    public static final ZoneId zoneId=ZoneId.of("Asia/Kolkata");
    private final ServiceCategoryRepository categoryRepo;
    private final SessionRepository sessionRepo;
    private final SessionSeatRepository sessionSeatRepo;
    private final SeatRepository seatRepo;
    private final OfferingStopRepository stopRepo;
    private final TicketTypeRepository ticketRepo;

    public PublicCatalogService(ServiceCategoryRepository scr,SessionSeatRepository ssr,SessionRepository sr,SeatRepository ser,
                                OfferingStopRepository osr,TicketTypeRepository ttr){
        categoryRepo=scr;
        sessionRepo=sr;
        sessionSeatRepo=ssr;
        seatRepo=ser;
        stopRepo=osr;
        ticketRepo=ttr;
    }
    @Transactional(readOnly = true)
    public List<CategoryView>categories(){
        return categoryRepo.findWithActiveOfferings(TenantStatus.active).stream()
                .map(m->new CategoryView(m.getCode(),m.getName())).toList();
    }
    @Transactional(readOnly = true)
    public List<SessionSummary>summaries(String category, String origin, String destination,
                                         String city, LocalDate date){
        Instant from;
        Instant to;
        if(date!=null){
            from=date.atStartOfDay(zoneId).toInstant();
            to=date.plusDays(1).atStartOfDay(zoneId).toInstant();
        }else {
            from=Instant.now();
            to=from.plus(90, ChronoUnit.DAYS);
        }
        List<UUID>ids=sessionRepo.searchOnSale(clean(category),clean(origin),clean(destination),clean(city),from,to);
        if(ids.isEmpty()){
            return List.of();
        }
        Map<UUID,Sessions>byId=sessionRepo.findAllById(ids).stream()
                .collect(Collectors.toMap(Sessions::getId, s->s));
        List<SessionSummary>results=new ArrayList<>();
        for (UUID id:ids){
            Sessions s=byId.get(id);
            if(s!=null){
                results.add(toSummary(s));
            }
        }
        return results;
    }

    @Transactional(readOnly = true)
    public SessionDetail detail(UUID id){
        Sessions s=bookable(id);
        List<TicketTypes>types=ticketRepo.findBySessionId(id);
        Offerings o=s.getOffering();
        Availability a=availability(s,types);
        return new SessionDetail(id,o.getId(),o.getTitle(),o.getDescription(),o.getCategory().getCode(),o.getPosterUrl(),
                o.getAttributes(),s.getTenant().getName(),cityOf(s),s.getStartsAt(),s.getEndsAt(),s.isSeated(),
                s.getCancellationPolicy(),
                stopRepo.findByOfferingIdOrderBySeq(o.getId()).stream().map(OfferingDtos.StopView::from).toList(),
                types.stream().map(SessionDtos.TicketTypeView::from).toList(),
                a.available(),a.minPrice());
    }

    @Transactional(readOnly = true)
    public SeatMapResponse seatMap(UUID id){
        Sessions s=bookable(id);
        if(!s.isSeated() || s.getResource()==null || s.getResource().getLayout()==null){
            throw  new ResponseStatusException(HttpStatus.BAD_REQUEST,"This layout has no seats");
        }
        Layouts layout=s.getResource().getLayout();
        Instant now=Instant.now();
        Map<UUID, SessionSeats>inventory=sessionSeatRepo.findBySession(id).stream().
                collect(Collectors.toMap(x->x.getId().getSeatId(),x->x));
        List<SeatMapSeat>list=new ArrayList<>();
        for(Seats seat:seatRepo.findByLayoutId(layout.getId())){
            SessionSeats ss=inventory.get(seat.getId());
            if(ss==null){
                continue;
            }
            list.add(new SeatMapSeat(seat.getId(),seat.getLabel(),seat.getSection(),
                    seat.getRowNo(),seat.getColNo(),seat.getAttributes(),liveStatus(ss,now),ss.getPrice()));
        }
        Comparator<Integer>nullsLast=Comparator.nullsLast(Comparator.naturalOrder());
        list.sort(Comparator.comparing(SeatMapSeat::rowNo,nullsLast)
                .thenComparing(SeatMapSeat::colNo,nullsLast));
        return new SeatMapResponse(id,layout.getLayoutJson(),list);
    }


    private String liveStatus(SessionSeats ss,Instant now){
        SeatStatus status=ss.getStatus();
        if(status==SeatStatus.held && ss.getHoldExpiresAt()!=null && ss.getHoldExpiresAt().isBefore(now)){
            return SeatStatus.available.name();
        }
        return status.name();
    }
    private static ResponseStatusException noFound(){
        return new ResponseStatusException(HttpStatus.NOT_FOUND,"Not Found");
    }
    private Sessions bookable(UUID id){
        Sessions s=sessionRepo.findById(id).orElseThrow(PublicCatalogService::noFound);
        boolean ok=s.getStatus().equals(SessionStatus.on_sale)
                && s.getStartsAt().isAfter(Instant.now())
                && s.getOffering().isActive()
                && s.getTenant().getStatus()==TenantStatus.active;
        if(!ok){
            throw noFound();
        }
        return s;
    }
    private SessionSummary toSummary(Sessions s){
        Offerings o=s.getOffering();
        Availability a=availability(s,ticketRepo.findBySessionId(s.getId()));
        return new SessionSummary(s.getId(),o.getId(),o.getTitle(), o.getCategory().getCode(),
                o.getPosterUrl(),s.getTenant().getName(),cityOf(s),s.getStartsAt(),s.getEndsAt(),
                s.isSeated(),a.available(),a.minPrice);
    }
    private record Availability (long available,Long minPrice){}
    private Availability availability(Sessions s,List<TicketTypes>types){
        if(s.isSeated()){
            return new Availability(sessionSeatRepo.countByStatus(s.getId(), SeatStatus.available),
                    sessionSeatRepo.minPrice(s.getId()));
        }
        long available=types.stream().
                mapToLong(t->t.getCapacity()==null?0:
                        Math.max(0, t.getCapacity())-t.getSoldCount()-t.getHeldCount()).sum();
        Long min=types.stream().map(TicketTypes::getBasePrice).min(Long::compare).orElse(null);
        return new Availability(available,min);
    }
    private String cityOf(Sessions s){
        Resources r=s.getResource();
        if(r==null||r.getVenue()==null){
            return null;
        }else{
            return r.getVenue().getCity();
        }
    }
    private String clean(String s){
        return s==null?"":s.trim();
    }
}
