package com.encore.auth;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank @Email @Size(max=254) String email,
    @NotBlank @Size(min = 8 , max = 72) String password,
    @NotBlank @Size(max = 100) String name ) 
    {
    
    //Compact constructor
    public RegisterRequest {
        email = email == null ? null : email.trim();
        name = name == null ? null : name.trim();
    }

    @AssertTrue(message = "must be at most 72 bytes")
    public boolean isPasswordWithinBcryptLimit(){
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
 
}

