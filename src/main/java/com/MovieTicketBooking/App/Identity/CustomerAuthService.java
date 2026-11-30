package com.MovieTicketBooking.App.Identity;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static com.MovieTicketBooking.App.Identity.CustomerAuthDtos.*;

@Service
@RequiredArgsConstructor
public class CustomerAuthService {

    private static final long TTL_SECONDS = 3600 * 8;

    private final CustomerRepository customers;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;          // (2) must exist as a bean in your JwtConfig

    @Transactional
    public TokenResponse signup(SignUpRequest req) {
        String email = req.email().trim().toLowerCase();
        if (customers.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        Customers c = new Customers();
        c.setEmail(email);
        c.setFullname(req.fullname().trim());
        c.setPasswordHash(passwordEncoder.encode(req.password()));
        customers.save(c);
        return token(c);
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest req) {
        Customers c = customers.findByEmail(req.email().trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        if (c.getPasswordHash() == null || !passwordEncoder.matches(req.password(), c.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        return token(c);
    }

    private TokenResponse token(Customers c) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(c.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(TTL_SECONDS))
                .claim("roles", List.of("CUSTOMER"))   // no tenantId: customers belong to no tenant
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String jwt = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(jwt, "Bearer", TTL_SECONDS);
    }
}