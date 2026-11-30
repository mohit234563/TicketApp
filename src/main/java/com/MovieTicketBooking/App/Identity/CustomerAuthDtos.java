package com.MovieTicketBooking.App.Identity;

import jakarta.validation.constraints.*;


public class CustomerAuthDtos {
    public record SignUpRequest(
            @NotNull String email,
            @NotNull @Size(min=8,max=72) String password,
            @NotNull String fullname
    ){}
    public record LoginRequest(@NotNull String email,@NotNull String password){}
    public record TokenResponse(String accessToken,String type,long expiresInSeconds){}
}
