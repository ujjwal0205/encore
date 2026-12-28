package com.encore.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.encore.common.config.EncoreProperties;
import com.encore.common.error.UnauthorizedException;
import com.encore.user.User;

@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    private static final String INVALID = "Refresh token is invalid or expired";

    private final RefreshTokenRepository repository;
    private final Duration tokenTtl;

    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository repository, EncoreProperties props){
        this.repository = repository;
        this.tokenTtl = props.refresh().tokenTtl();
    }

    // Rotate Result
    public record Rotation(User user, String refreshToken) {
    }

    //Login
    @Transactional
    public String issueNewFamily(User user) {
        return create(user, UUID.randomUUID(), Instant.now()).rawToken();
    }

    // noRollbackFor
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Rotation rotate(String rawToken){

        if(rawToken == null || rawToken.isBlank()){
            throw new UnauthorizedException(INVALID);
        }

        Instant now = Instant.now();

        // Two tabs comes simultaneously
        RefreshToken current = repository.findByTokenHashForUpdate(hash(rawToken))
                .orElseThrow(() -> new UnauthorizedException(INVALID));

        if(current.isRevoked()){
            log.warn("Refresh token reuse detected. revoking family {}", current.getFamilyId());
            repository.revokeFamily(current.getFamilyId(), now);
            throw new UnauthorizedException(INVALID);
        }
        if(current.isExpired(now)){
            throw new UnauthorizedException(INVALID);
        }

        Created next = create(current.getUser(), current.getFamilyId(), now);
        current.rotateTo(next.entity(), now);
        return new Rotation(current.getUser(), next.rawToken());
    }

    // Logout
    @Transactional
    public void revokeFamilyOf(String rawToken){
        if(rawToken == null || rawToken.isBlank()){
            return;
        }
        repository.findByTokenHashForUpdate(hash(rawToken))
                .ifPresent(token -> repository.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    // Inside Helper function: saved entity + real token(only real goes to cookie)
    private record Created(RefreshToken entity, String rawToken){
    }

    //Creates a random Refresh token.
    private Created create(User user, UUID familyId, Instant now){
        // 32 random bytes = 256 bits. URL-safe BASE64.
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken entity = repository.save(new RefreshToken(user, hash(rawToken), familyId, now.plus(tokenTtl)));
        return new Created(entity, rawToken);
    }

    // SHA-256 -> 64 hex characters. Same input = same hash,
    static String hash(String rawToken){
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

}
