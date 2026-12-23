package com.encore.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.encore.TestcontainersConfiguration;
import com.encore.user.Role;
import com.encore.user.User;
import com.encore.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Login, token ke andar kya hai, /me, aur nakli/kharab tokens ka reject hona.
 * Har attack test ek asli attack hai: inka pass hona saboot hai ki JWT setup sahi hai.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoginTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtEncoder jwtEncoder;
    @Autowired private JwtDecoder jwtDecoder;

    // Test user seedha DB mein (register API ka test AuthControllerTests mein ho chuka hai)
    private User createUser(String email) {
        return userRepository.saveAndFlush(
                new User(email, passwordEncoder.encode("s3cret-pass"), "Test User", Role.CUSTOMER));
    }

    // Login karo aur response body string mein lo
    private String login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andReturn().getResponse().getContentAsString();
    }

    // Body se sirf accessToken nikaalo
    private String loginAndGetToken(String email) throws Exception {
        return JsonPath.read(login(email, "s3cret-pass"), "$.accessToken");
    }

    @Test
    void loginReturnsBearerToken() throws Exception {
        createUser("login-ok@example.com");

        // Capital letters + spaces: login bhi email normalize karta hai
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": " Login-OK@example.com ", "password": "s3cret-pass"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900)); // 15 min
    }

    @Test
    void tokenCarriesOnlyIdRolesAndIssuer() throws Exception {
        User user = createUser("claims@example.com");

        // Asli decoder se kholo: signature bhi check hota hai
        Jwt jwt = jwtDecoder.decode(loginAndGetToken("claims@example.com"));

        assertThat(jwt.getSubject()).isEqualTo(user.getId().toString());
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("CUSTOMER");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("encore");
        assertThat(jwt.getExpiresAt()).isAfter(Instant.now().plus(14, ChronoUnit.MINUTES));
        // Payload sab padh sakte hain: email jaisa data andar nahi hona chahiye
        assertThat(jwt.getClaims()).doesNotContainKey("email");
    }

    @Test
    void tokenOpensMeEndpoint() throws Exception {
        createUser("me@example.com");
        String token = loginAndGetToken("me@example.com");

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("me@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void wrongPasswordAndUnknownEmailLookIdentical() throws Exception {
        createUser("known@example.com");

        String wrongPassword = login("known@example.com", "wrong-pass");
        String unknownEmail = login("nobody@example.com", "s3cret-pass");

        // Attacker dono responses mein koi farak nahi dhoondh sakta
        assertThat(wrongPassword).contains("Invalid email or password");
        assertThat(unknownEmail).isEqualTo(wrongPassword);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "known@example.com", "password": "wrong-pass"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void veryLongPasswordIs401Not500() throws Exception {
        createUser("long@example.com");

        // BCrypt ki 72-byte limit se bada: crash nahi, bas galat password
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "long@example.com", "password": "%s"}
                                """.formatted("x".repeat(100))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blankFieldsReturn400() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "", "password": ""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        // Asli secret se sahi signed, lekin 45 min pehle expire ho chuka
        Instant past = Instant.now().minus(1, ChronoUnit.HOURS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("encore")
                .subject(UUID.randomUUID().toString())
                .issuedAt(past)
                .expiresAt(past.plus(15, ChronoUnit.MINUTES))
                .claim("roles", List.of("CUSTOMER"))
                .build();
        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        createUser("tamper@example.com");
        // JWT = header.payload.signature
        String[] parts = loginAndGetToken("tamper@example.com").split("\\.");

        // Attack: payload mein CUSTOMER → ADMIN, purana signature rakho
        Base64.Decoder decoder = Base64.getUrlDecoder();
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String payload = new String(decoder.decode(parts[1]), StandardCharsets.UTF_8);
        String forged = encoder.encodeToString(payload.replace("CUSTOMER", "ADMIN").getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + forged + "." + parts[2];

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() throws Exception {
        // Attacker ka apna random secret: format sahi, signature hamara nahi
        byte[] otherSecret = new byte[32];
        new SecureRandom().nextBytes(otherSecret);
        JwtEncoder attackerEncoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(new SecretKeySpec(otherSecret, "HmacSHA256")));

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("encore")
                .subject(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(15, ChronoUnit.MINUTES))
                .claim("roles", List.of("ADMIN"))
                .build();
        String token = attackerEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unsignedAlgNoneTokenIsRejected() throws Exception {
        // Purana attack: header mein "alg":"none", signature khaali
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = encoder.encodeToString("""
                {"iss":"encore","sub":"%s","roles":["ADMIN"],"exp":%d}
                """.formatted(UUID.randomUUID(), Instant.now().plusSeconds(900).getEpochSecond())
                .getBytes(StandardCharsets.UTF_8));

        // Aakhir mein "." ke baad kuch nahi = koi signature nahi
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + header + "." + payload + "."))
                .andExpect(status().isUnauthorized());
    }
}
