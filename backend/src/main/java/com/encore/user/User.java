package com.encore.user;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 'users table ki ek row = ek User object.'
 */

@Entity
//'user' Postgres mein reserved word hai, isiliye table ka name 'users'
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false ,length = 20)
    private Role role;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    //JPA ko khaali constructor chahiye: DB se padhte waqt pehle khaali object
    //banata hai, phir fields bharta hai.
    protected User(){
    }

    //Naya user sirf poori validated fields ke sath.
    public User(String email, String passwordHash, String name, Role role){
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
        this.role = role;
    }

    // Setters nahi, taki koi kahi se bhi user.setRole(ADMIN) na kar sake.
    // Badlav sirf naam wale method se, jaise changeRole (admin ka kaam, UserService mein check).
    public void changeRole(Role newRole){
        this.role = newRole;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail(){
        return email;
    }

    public String getPasswordHash(){
        return passwordHash;
    }

    public String getName(){
        return name;
    }

    public Role getRole(){
        return role;
    }

    public Instant getCreatedAt(){
        return createdAt;
    }
}
