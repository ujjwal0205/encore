package com.encore.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.encore.common.config.EncoreProperties;
import com.encore.user.User;

@Service
public class JwtService {
    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final Duration accessTokenTtl;

    public JwtService(JwtEncoder jwtEncoder , EncoreProperties props){
        this.jwtEncoder = jwtEncoder;
        this.issuer = props.jwt().issuer();
        this.accessTokenTtl = props.jwt().accessTokenTtl();
    }

    public TokenResponse issueAccessToken(User user){
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(issuer)
            .subject(user.getId().toString())
            .issuedAt(now)
            .expiresAt(now.plus(accessTokenTtl))
            .claim("roles", List.of(user.getRole().name()))
            .build();

            // Header
            JwsHeader header =  JwsHeader.with(MacAlgorithm.HS256).build();

            String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

            return new TokenResponse(token , "Bearer", accessTokenTtl.toSeconds());
    }

}
