package com.encore.auth;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.encore.common.config.EncoreProperties;

@Component
public class RefreshCookie {

    public static final String NAME = "encore_refresh";
    private static final String PATH = "/api/auth";

    private final Duration maxAge;
    private final boolean secure;

    public RefreshCookie(EncoreProperties props){
        this.maxAge = props.refresh().tokenTtl();
        this.secure = props.refresh().cookieSecure();
    }

    public ResponseCookie create(String rawToken){
        return build(rawToken, maxAge);
    }

    public ResponseCookie clear(){
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration age){
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(age)
                .build();
    }

}
