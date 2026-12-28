package com.encore.user;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.encore.common.error.ConflictException;
import com.encore.common.error.ResourceNotFoundException;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository){
        this.userRepository = userRepository;
    }

    // readOnly
    @Transactional(readOnly = true)
    public  UserResponse getById( UUID id){
        return  userRepository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public UserResponse changeRole(UUID actorId, UUID targetId, Role newRole) {
        // Lockout Protection: if an admin makes themselves a customer, no admin may be left
        if(actorId.equals(targetId)){
            throw new ConflictException("You cannot change your own role");
        }

        User user = userRepository.findById(targetId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Role oldRole = user.getRole();

        user.changeRole(newRole);

        log.info("Admin {} changed role of user {} from {} to {}", actorId, targetId, oldRole, newRole);
        return UserResponse.from(user);
    }
}
