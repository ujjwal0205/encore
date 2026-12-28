package com.encore.auth;

import java.util.Locale;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.encore.common.error.ConflictException;
import com.encore.user.Role;
import com.encore.user.User;
import com.encore.user.UserRepository;
import com.encore.user.UserResponse;


@Service
public class AuthService {

    private static final String EMAIL_TAKEN = "Email is already registered";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    private final String dummyPasswordHash;


    //Constructor Injection || Dependency Injection.
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder , JwtService jwtService,
        RefreshTokenService refreshTokenService){
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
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

    @Transactional
    public LoginResult login(LoginRequest request){
        Optional<User> user = userRepository.findByEmail(normalizeEmail(request.email()));

        String hash = user.map(u -> u.getPasswordHash()).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if(user.isEmpty() || !passwordMatches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        User found = user.get();
        return new LoginResult(jwtService.issueAccessToken(found), refreshTokenService.issueNewFamily(found));
    }

    public LoginResult refresh(String rawRefreshToken){
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);

        return new LoginResult(jwtService.issueAccessToken(rotation.user()), rotation.refreshToken());
    }

    public void logout(String rawRefreshToken){
        refreshTokenService.revokeFamilyOf(rawRefreshToken);
    }

    static String normalizeEmail(String email){
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
