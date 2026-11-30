package com.MovieTicketBooking.App.Catalog;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/public")
public class PublicController {
    public final PublicCatalogService service;
    public PublicController(PublicCatalogService service){
        this.service=service;
    }
    @GetMapping("/categories")
    public List<PublicDtos.CategoryView> categoryViewList(){
        return service.categories();
    }
    @GetMapping("/sessions")
    public List<PublicDtos.SessionSummary>summeries(@RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String origin,
                                                    @RequestParam(required = false) String destination,
                                                    @RequestParam(required = false) String city,
                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.summaries(category, origin, destination, city, date);
    }
    @GetMapping("/sessions/{id}")
    public PublicDtos.SessionDetail detail(@PathVariable UUID sessionId){
        return  service.detail(sessionId);
    }
    @GetMapping("/session/{id}/seats")
    public PublicDtos.SeatMapResponse seatMapResponse(@PathVariable UUID sessionId){
        return service.seatMap(sessionId);
    }
}
