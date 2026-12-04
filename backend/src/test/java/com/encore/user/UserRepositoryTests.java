package com.encore.user;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.encore.TestcontainersConfiguration;

/**
 * Repository + entity mapping ko ASLI Postgres pe test karta hai.
 * @DataJpaTest sirf JPA wala hissa load karta hai (web/security nahi), isliye tez hai.
 * Har test ek transaction mein chalta hai aur end mein ROLLBACK: tests ek doosre ka data nahi dekhte.
 */
@DataJpaTest
//Default: in-memory DB laga deta. None = jo Datasource hai whi use karo
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class UserRepositoryTests {
    
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void saveAndFindsUserByEmail(){
        //saveandFlush
        userRepository.saveAndFlush(new User("asha@example.com", "hash","Asha",Role.CUSTOMER));

        var found = userRepository.findByEmail("asha@example.com");

        assertThat(found).isPresent();

        assertThat(found.get().getId()).isNotNull();
        assertThat(found.get().getCreatedAt()).isNotNull();
        assertThat(found.get().getRole()).isEqualTo(Role.CUSTOMER);

        assertThat(userRepository.existsByEmail("asha@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("nobody@example.com")).isFalse();
    }

    @Test
    void storeRoleAsText(){
        var user = userRepository.saveAndFlush(new User("org@example.com","hash","Org",Role.ORGANIZER));

        //JPA ko bypass karke seedha column padho
        String role = jdbcTemplate.queryForObject(
            "Select role FROM users where id = ?", String.class, user.getId());

        // Ordinal hota toh yaha "1" aata
        assertThat(role).isEqualTo("ORGANIZER");
    }

    @Test
    void rejectsSameEmailWithDifferentCase(){
        userRepository.saveAndFlush(new User("Ravi@Example.com","hash","Ravi", Role.CUSTOMER));

        //Small email alag case: lower(email) unique index ko ise rokna chahiye
        assertThatThrownBy(() -> userRepository.saveAndFlush(
            new User("ravi@example.com", "hash","Ravi 2" , Role.CUSTOMER)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}
