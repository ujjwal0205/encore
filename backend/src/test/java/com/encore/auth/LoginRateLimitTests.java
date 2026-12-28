package com.encore.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.encore.TestcontainersConfiguration;
import com.encore.common.config.EncoreProperties;
import com.encore.user.Role;
import com.encore.user.User;
import com.encore.user.UserRepository;

/**
 * Login rate limit: (IP + email) ki ek baalti. Khaali hui toh 429 + Retry-After.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoginRateLimitTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private EncoreProperties props;

    // Har test ka naya email = nayi baalti, taaki tests ek doosre ki limit na khaayein
    private User createUser() {
        String email = "rl-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(
                new User(email, passwordEncoder.encode("s3cret-pass"), "Rate Limit User", Role.CUSTOMER));
    }

    // remoteAddr = request kis IP se aayi (MockMvc ka default 127.0.0.1)
    private MockHttpServletResponse login(String email, String password, String ip) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .with(request -> {
                            request.setRemoteAddr(ip);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andReturn().getResponse();
    }

    // Baalti khaali karo: 'capacity' baar galat password (har baar 401)
    private void exhaust(String email, String ip) throws Exception {
        int capacity = props.rateLimit().login().capacity();
        for (int i = 0; i < capacity; i++) {
            assertThat(login(email, "wrong-pass", ip).getStatus()).isEqualTo(401);
        }
    }

    @Test
    void attemptAfterLimitGets429WithRetryAfter() throws Exception {
        User user = createUser();
        exhaust(user.getEmail(), "198.51.100.1");

        // Sahi password bhi ab nahi chalega: BCrypt tak request pahunchti hi nahi
        MockHttpServletResponse blocked = login(user.getEmail(), "s3cret-pass", "198.51.100.1");

        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getContentAsString()).contains("Too many login attempts");
        // Retry-After = kitne second baad baalti mein agla token (1 se period tak)
        long retryAfter = Long.parseLong(blocked.getHeader(HttpHeaders.RETRY_AFTER));
        assertThat(retryAfter).isBetween(1L, props.rateLimit().login().period().toSeconds());
    }

    @Test
    void limitIsPerEmail() throws Exception {
        User blocked = createUser();
        User other = createUser();
        exhaust(blocked.getEmail(), "198.51.100.2");

        // Same IP, doosra account: uski apni baalti (office mein sab ek IP pe hote hain)
        assertThat(login(other.getEmail(), "s3cret-pass", "198.51.100.2").getStatus()).isEqualTo(200);
    }

    @Test
    void limitIsPerIp() throws Exception {
        User user = createUser();
        exhaust(user.getEmail(), "198.51.100.3");

        // Attacker ki IP pe block, asli user doosri jagah se login kar sakta hai
        assertThat(login(user.getEmail(), "s3cret-pass", "203.0.113.9").getStatus()).isEqualTo(200);
    }

    @Test
    void emailCaseAndSpacesDoNotBypassLimit() throws Exception {
        User user = createUser();
        exhaust(user.getEmail(), "198.51.100.4");

        // " RL-...@EXAMPLE.COM " bhi wahi baalti: key mein normalized email
        String sneaky = "  " + user.getEmail().toUpperCase() + "  ";
        assertThat(login(sneaky, "s3cret-pass", "198.51.100.4").getStatus()).isEqualTo(429);
    }

    @Test
    void invalidRequestDoesNotUseUpAttempts() throws Exception {
        User user = createUser();

        // @Valid fail (400) limiter se PEHLE: khaali password baalti nahi khaata
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .with(request -> {
                                request.setRemoteAddr("198.51.100.5");
                                return request;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email": "%s", "password": ""}
                                    """.formatted(user.getEmail())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors").isArray());
        }
        assertThat(login(user.getEmail(), "s3cret-pass", "198.51.100.5").getStatus()).isEqualTo(200);
    }
}
