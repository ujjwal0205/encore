package com.encore.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import com.encore.TestcontainersConfiguration;
import com.encore.user.Role;
import com.encore.user.User;
import com.encore.user.UserRepository;
import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * Refresh token: cookie ki settings, DB mein sirf hash, rotation, reuse detection,
 * expiry, logout, aur refresh pe taaza role.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RefreshTokenTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private JwtDecoder jwtDecoder;

    // Har test ka apna user (random email), taaki tests ek doosre ke tokens na chhuein
    private User createUser() {
        String email = "rt-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(
                new User(email, passwordEncoder.encode("s3cret-pass"), "Refresh User", Role.CUSTOMER));
    }

    private MockHttpServletResponse login(User user) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "s3cret-pass"}
                                """.formatted(user.getEmail())))
                .andExpect(status().isOk())
                .andReturn().getResponse();
    }

    // Browser jaisa: refresh cookie ke saath POST /api/auth/refresh
    private MockHttpServletResponse refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(RefreshCookie.NAME, refreshToken)))
                .andReturn().getResponse();
    }

    // Response ke Set-Cookie se refresh token ki value
    private static String cookieValue(MockHttpServletResponse response) {
        Cookie cookie = response.getCookie(RefreshCookie.NAME);
        assertThat(cookie).as("Set-Cookie " + RefreshCookie.NAME).isNotNull();
        return cookie.getValue();
    }

    private static String accessToken(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.accessToken");
    }

    @Test
    void loginSetsHardenedRefreshCookie() throws Exception {
        User user = createUser();

        // Har attribute ek attack rokta hai (HttpOnly = XSS, SameSite = CSRF, Path = kam exposure)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "s3cret-pass"}
                                """.formatted(user.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(RefreshCookie.NAME + "=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=604800"))); // 7 din
    }

    @Test
    void databaseStoresOnlyTheHash() throws Exception {
        User user = createUser();
        String raw = cookieValue(login(user));

        String stored = jdbcTemplate.queryForObject(
                "SELECT token_hash FROM refresh_tokens WHERE user_id = ?", String.class, user.getId());

        // DB mein SHA-256 hex (64 chars), asli token nahi
        assertThat(stored).isNotEqualTo(raw).hasSize(64).isEqualTo(RefreshTokenService.hash(raw));
        Integer rawMatches = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE token_hash = ?", Integer.class, raw);
        assertThat(rawMatches).isZero();
    }

    @Test
    void refreshRotatesTokenAndIssuesWorkingAccessToken() throws Exception {
        User user = createUser();
        String first = cookieValue(login(user));

        MockHttpServletResponse response = refresh(first);
        assertThat(response.getStatus()).isEqualTo(200);

        // Rotation: har refresh pe NAYA refresh token
        String second = cookieValue(response);
        assertThat(second).isNotEqualTo(first);

        // Naya access token kaam karta hai
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(response)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(user.getEmail()));

        // Purana token DB mein revoked ho gaya
        String revokedAt = jdbcTemplate.queryForObject(
                "SELECT revoked_at::text FROM refresh_tokens WHERE token_hash = ?", String.class,
                RefreshTokenService.hash(first));
        assertThat(revokedAt).isNotNull();
    }

    @Test
    void reusingRotatedTokenRevokesWholeFamily() throws Exception {
        User user = createUser();
        String first = cookieValue(login(user));
        String second = cookieValue(refresh(first));

        // Attacker ne 'first' chura liya tha aur ab use karta hai
        MockHttpServletResponse replay = refresh(first);
        assertThat(replay.getStatus()).isEqualTo(401);
        assertThat(replay.getContentAsString()).contains("Refresh token is invalid or expired");

        // Asli user ka sabse naya token bhi ab band (poori family revoke).
        // noRollbackFor ke bina ye line fail hoti: revoke rollback ho jaata
        assertThat(refresh(second).getStatus()).isEqualTo(401);
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        User user = createUser();
        String raw = cookieValue(login(user));

        // 7 din ka intezaar nahi: DB mein expiry peeche kar do
        jdbcTemplate.update("UPDATE refresh_tokens SET expires_at = now() - interval '1 minute' WHERE token_hash = ?",
                RefreshTokenService.hash(raw));

        assertThat(refresh(raw).getStatus()).isEqualTo(401);
    }

    @Test
    void refreshWithoutCookieOrWithUnknownTokenIs401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized());
        assertThat(refresh("not-a-real-token").getStatus()).isEqualTo(401);
    }

    @Test
    void logoutClearsCookieAndRevokesToken() throws Exception {
        User user = createUser();
        String raw = cookieValue(login(user));

        // Max-Age=0 = browser cookie mita deta hai
        mockMvc.perform(post("/api/auth/logout").cookie(new Cookie(RefreshCookie.NAME, raw)))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        // Server pe bhi band: kisi ne cookie copy kar li ho toh bhi bekaar
        assertThat(refresh(raw).getStatus()).isEqualTo(401);

        // Idempotent: bina cookie ke logout bhi 204
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent());
    }

    @Test
    void refreshPicksUpRoleChanges() throws Exception {
        User user = createUser();
        String raw = cookieValue(login(user));

        // Admin ne role badla (abhi admin panel nahi, isliye seedha SQL)
        jdbcTemplate.update("UPDATE users SET role = 'ORGANIZER' WHERE id = ?", user.getId());

        // Refresh user ko DB se padhta hai, isliye naye access token mein naya role
        String token = accessToken(refresh(raw));
        assertThat(jwtDecoder.decode(token).getClaimAsStringList("roles")).containsExactly("ORGANIZER");
    }
}
