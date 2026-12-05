package com.encore.auth;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.encore.common.error.ConflictException;
import com.encore.user.Role;
import com.encore.user.User;
import com.encore.user.UserRepository;


@Service
public class AuthService {
    
    private static final String EMAIL_TAKEN = "Email is already registered";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;


    //Constructor Injection || Dependency Injection.
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder){
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request){
        String email = normalizeEmail(request.email());

        if(userRepository.existsByEmail(email)){
            throw new ConflictException(EMAIL_TAKEN);
        }


        //Create new User object
        User user = new User(
            email,
            passwordEncoder.encode(request.password()),
            request.name(),
            Role.CUSTOMER
        );

        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(EMAIL_TAKEN);
        }

        //Returning the response in API
        return UserResponse.from(user);
    }

    static String normalizeEmail(String email){
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
