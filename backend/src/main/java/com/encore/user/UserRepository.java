package com.encore.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Sirf interface, Implementation Spring Data khud banata hai, method ke NAAM se.
 */
public interface UserRepository  extends JpaRepository<User, UUID>{

    //Optional: user mile ya na mile, null kabhi nhi
    Optional<User> findByEmail(String email);
    

    // Select count(*) > 0 ... where email =  ? (poora user load nhi krta)
    boolean existsByEmail(String email);
}
