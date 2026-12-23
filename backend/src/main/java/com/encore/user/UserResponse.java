package com.encore.user;

import java.time.Instant;
import java.util.UUID;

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
