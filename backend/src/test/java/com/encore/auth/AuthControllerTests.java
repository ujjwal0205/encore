package com.encore.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.encore.TestcontainersConfiguration;
import com.encore.user.Role;
import com.encore.user.UserRepository;

/**
 * Poori app (HTTP → validation → service → asli Postgres) ke saath register API ke tests.
 * Tests rollback NAHI hote, isliye har test ka email alag hai.
 */
@SpringBootTest
@AutoConfigureMockMvc // poori app ke saath MockMvc (nakli HTTP, bina port ke)
@Import(TestcontainersConfiguration.class)
class AuthControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    // Helper: har test mein same 3 lines na likhni padein
    private ResultActions register(String json) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void registersNewCustomer() throws Exception {
        // Spaces aur capital letters jaan-boojh ke: normalize hona chahiye
        register("""
                {"email": "  Asha@Example.com ", "password": "s3cret-pass", "name": " Asha "}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.name").value("Asha"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                // Password kisi bhi roop mein response mein nahi
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void storesBcryptHashNotPlainPassword() throws Exception {
        register("""
                {"email": "hash@example.com", "password": "s3cret-pass", "name": "Hash"}
                """)
                .andExpect(status().isCreated());

        // orElseThrow: Optional khaali ho toh test yahin fail
        String stored = userRepository.findByEmail("hash@example.com").orElseThrow().getPasswordHash();

        assertThat(stored).startsWith("{bcrypt}");
        assertThat(stored).doesNotContain("s3cret-pass");
    }

    @Test
    void ignoresRoleSentByClient() throws Exception {
        register("""
                {"email": "sneaky@example.com", "password": "s3cret-pass", "name": "Sneaky", "role": "ADMIN"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        // DB mein bhi CUSTOMER, sirf response mein nahi
        assertThat(userRepository.findByEmail("sneaky@example.com").orElseThrow().getRole())
                .isEqualTo(Role.CUSTOMER);
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        register("""
                {"email": "not-an-email", "password": "short", "name": "X"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                // $.errors[*].field = har error ka 'field', order koi bhi ho
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("email", "password")));
    }

    @Test
    void rejectsPasswordLongerThan72Bytes() throws Exception {
        // 30 emoji = 30 characters (@Size pass) lekin UTF-8 mein 120 bytes
        String password = "😀".repeat(30);

        register("""
                {"email": "emoji@example.com", "password": "%s", "name": "Emoji"}
                """.formatted(password))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("passwordWithinBcryptLimit")));
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() throws Exception {
        register("""
                {"email": "ravi@example.com", "password": "s3cret-pass", "name": "Ravi"}
                """)
                .andExpect(status().isCreated());

        register("""
                {"email": "RAVI@example.com", "password": "other-pass", "name": "Ravi 2"}
                """)
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Email is already registered"));
    }
}
