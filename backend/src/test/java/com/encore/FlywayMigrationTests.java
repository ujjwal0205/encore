package com.encore;

/**
 * check karta hai ki saari migrations ek khaali, asli Postgress pe chal jati hai
 */
import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class) //temporary postgress container
@SpringBootTest
class FlywayMigrationTests {

    //Test ka object Junit Banata hai, isliye yahan @Autowired likhna padta hai.
    // Main code mein hum constructor injection he use karenge.
    
    @Autowired
    private Flyway flyway;

    @Test
    void allMigrationsAreApplied() {
        // kam se kam ek migration chali ho (file mili hi nahi to fail hoga)
        assertThat(flyway.info().applied()).isNotEmpty();

        //koi migration chalne se bachi na ho
        assertThat(flyway.info().pending()).isEmpty();
    }
}