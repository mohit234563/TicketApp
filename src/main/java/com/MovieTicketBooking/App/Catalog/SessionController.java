package com.MovieTicketBooking.App.Catalog;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import static com.MovieTicketBooking.App.Catalog.SessionDtos.*;
import java.util.*;
@RestController
@RequestMapping("/api/tenant/session")
public class SessionController {
    private final SessionService service;
    public SessionController(SessionService ser){
        service=ser;
    }
    @GetMapping
    public List<SessionResponse>list(@RequestParam(required = false)  UUID id){
        return service.list(id);
    }
    @GetMapping("/{id}")
    public SessionResponse get(@PathVariable UUID id){
        return service.get(id);
    }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse create(@Valid @RequestBody SessionRequest req){
        return service.create(req);
    }

    @PostMapping("/{id}/publish")
    public SessionResponse publish(@PathVariable UUID id) {
        return service.publish(id);
    }

    @PostMapping("/{id}/cancel")
    public SessionResponse cancel(@PathVariable UUID id) {
        return service.cancel(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDraft(@PathVariable UUID id) {
        service.deleteDraft(id);
    }

}
