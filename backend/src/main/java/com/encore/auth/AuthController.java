package com.encore.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.encore.user.UserResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshCookie refreshCookie;
    private final LoginRateLimiter loginRateLimiter;

    public AuthController(AuthService authService, RefreshCookie refreshCookie,
                          LoginRateLimiter loginRateLimiter) {
        this.authService = authService;
        this.refreshCookie = refreshCookie;
        this.loginRateLimiter = loginRateLimiter;
    }

    //POST /api/auth/register
    // @RequestBody: JSON -> RegisterRequest (JSON)
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request){
        return authService.register(request);
    }

    //POST /api/auth/login -> 200 + accessToken
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest httpRequest) {
        loginRateLimiter.check(httpRequest.getRemoteAddr(), request.email());
        return withRefreshCookie(authService.login(request));
    }

    //POST /api/auth/refresh -> cookie se refresh token, naya cookie + naya access token
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        return withRefreshCookie(authService.refresh(refreshToken));
    }

    //POST /api/auth/logout -> 204, cookie mitao
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.clear().toString())
                .build();
    }

    private ResponseEntity<TokenResponse> withRefreshCookie(LoginResult result){
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.create(result.refreshToken()).toString())
                .body(result.tokens());
    }
}
