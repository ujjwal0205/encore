package com.encore.auth;

import java.time.Instant;
import java.util.UUID;

import com.encore.user.Role;
import com.encore.user.User;

public record UserResponse(
    UUID id, 
    String email,
    String name,
    Role role,
    Instant createdAt
) {

    //Static factory: entity -> DTO badalne ki ek hi jagaha
    public static UserResponse from(User user){
        return new UserResponse(
            user.getId(),
            user.getEmail(),
            user.getName(),
            user.getRole(),
            user.getCreatedAt()
        );
    }
} 
