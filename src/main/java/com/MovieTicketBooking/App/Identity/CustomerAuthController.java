package com.MovieTicketBooking.App.Identity;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/customer")
@RequiredArgsConstructor
public class CustomerAuthController {
    private final CustomerAuthService service;
    @PostMapping("/signup")
    public CustomerAuthDtos.TokenResponse signup(@Valid @RequestBody CustomerAuthDtos.SignUpRequest req){
        return service.signup(req);
    }
    @PostMapping("/login")
    public CustomerAuthDtos.TokenResponse login(@Valid @RequestBody CustomerAuthDtos.LoginRequest req){
        return service.login(req);
    }
}
