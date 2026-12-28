package com.encore.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.encore.TestcontainersConfiguration;
import com.encore.auth.JwtService;
import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * Admin ka role badalna: URL rule (/api/admin/**), @PreAuthorize (service pe),
 * self-lockout se bachav, aur refresh pe naya role.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AdminUserTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private JwtDecoder jwtDecoder;
    @Autowired private UserService userService;

    // Har test ka apna user (random email), taaki tests ek doosre ko na chhuein
    private User createUser(Role role) {
        String email = "admin-test-" + UUID.randomUUID() + "@example.com";
        return userRepository.saveAndFlush(
                new User(email, passwordEncoder.encode("s3cret-pass"), "Admin Test", role));
    }

    // Login endpoint ke bajaye seedha JwtService: yahan login nahi, role check test ho raha hai
    private String tokenFor(User user) {
        return jwtService.issueAccessToken(user).accessToken();
    }

    private ResultActions changeRole(String token, UUID targetId, String role) throws Exception {
        var request = patch("/api/admin/users/{id}/role", targetId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role": "%s"}
                        """.formatted(role));
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private Role roleInDb(User user) {
        return userRepository.findById(user.getId()).orElseThrow().getRole();
    }

    @Test
    void adminCanPromoteCustomerToOrganizer() throws Exception {
        User admin = createUser(Role.ADMIN);
        User customer = createUser(Role.CUSTOMER);

        changeRole(tokenFor(admin), customer.getId(), "ORGANIZER")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(customer.getId().toString()))
                .andExpect(jsonPath("$.role").value("ORGANIZER"))
                // Response mein password hash kabhi nahi
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // Dirty checking ne commit pe UPDATE chalaya: DB mein bhi badla
        assertThat(roleInDb(customer)).isEqualTo(Role.ORGANIZER);
    }

    @Test
    void customerAndOrganizerGet403AndNothingChanges() throws Exception {
        User target = createUser(Role.CUSTOMER);

        for (Role role : List.of(Role.CUSTOMER, Role.ORGANIZER)) {
            changeRole(tokenFor(createUser(role)), target.getId(), "ADMIN")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail").value("You do not have permission to do this"));
        }
        // Khud ko ya kisi ko admin banane ki koshish fail: DB same
        assertThat(roleInDb(target)).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void withoutTokenIs401() throws Exception {
        User target = createUser(Role.CUSTOMER);

        // 401 (kaun ho?) aur 403 (pata hai kaun ho, lekin ijazat nahi) alag hain
        changeRole(null, target.getId(), "ORGANIZER")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCannotChangeOwnRole() throws Exception {
        User admin = createUser(Role.ADMIN);

        // Lockout protection: aakhri admin khud ko customer bana de toh koi admin nahi bachega
        changeRole(tokenFor(admin), admin.getId(), "CUSTOMER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You cannot change your own role"));

        assertThat(roleInDb(admin)).isEqualTo(Role.ADMIN);
    }

    @Test
    void unknownUserIs404() throws Exception {
        User admin = createUser(Role.ADMIN);

        changeRole(tokenFor(admin), UUID.randomUUID(), "ORGANIZER")
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidOrMissingRoleIs400() throws Exception {
        User admin = createUser(Role.ADMIN);
        User target = createUser(Role.CUSTOMER);

        // Enum mein nahi: JSON → Role convert hi nahi hota
        changeRole(tokenFor(admin), target.getId(), "SUPERADMIN")
                .andExpect(status().isBadRequest());

        // role field hi nahi: @NotNull
        mockMvc.perform(patch("/api/admin/users/{id}/role", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFor(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("role"));

        assertThat(roleInDb(target)).isEqualTo(Role.CUSTOMER);
    }

    // Defense in depth: URL rule ke bina bhi (seedha service call) @PreAuthorize rokta hai.
    // Kal koi job ya doosra service ise bulaye, tab bhi taala lagega
    @Test
    @WithMockUser(roles = "CUSTOMER")
    void serviceMethodIsGuardedEvenWithoutHttp() {
        User target = createUser(Role.CUSTOMER);

        assertThatThrownBy(() -> userService.changeRole(UUID.randomUUID(), target.getId(), Role.ADMIN))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(roleInDb(target)).isEqualTo(Role.CUSTOMER);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void serviceMethodAllowsAdmin() {
        User target = createUser(Role.CUSTOMER);

        UserResponse response = userService.changeRole(UUID.randomUUID(), target.getId(), Role.ORGANIZER);

        assertThat(response.role()).isEqualTo(Role.ORGANIZER);
    }

    // 1.5 se jod: promote hone ke baad agla /refresh naye role wala access token deta hai
    @Test
    void promotedUserGetsNewRoleOnNextRefresh() throws Exception {
        User admin = createUser(Role.ADMIN);
        User customer = createUser(Role.CUSTOMER);

        Cookie refreshCookie = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "s3cret-pass"}
                                """.formatted(customer.getEmail())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("encore_refresh");
        assertThat(refreshCookie).isNotNull();

        changeRole(tokenFor(admin), customer.getId(), "ORGANIZER").andExpect(status().isOk());

        String body = mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(body, "$.accessToken");

        assertThat(jwtDecoder.decode(accessToken).getClaimAsStringList("roles")).containsExactly("ORGANIZER");
    }
}
