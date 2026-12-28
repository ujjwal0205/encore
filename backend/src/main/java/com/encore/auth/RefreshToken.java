package com.encore.auth;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import com.encore.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // First relationship: Many tokens -> one user
    //optional = false: every token needs to have a user
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id" , nullable = false)
    private User user;

    @Column(name = "token_hash" , nullable = false , length = 64)
    private String tokenHash;

    @Column(name = "family_id" , nullable = false)
    private UUID familyId;

    @CreationTimestamp
    @Column(name = "created_at" , nullable = false , updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "replaced_by")
    private UUID replacedBy;

    // for JPA
    protected RefreshToken(){
    }

    public RefreshToken(User user, String tokenHash, UUID familyId, Instant expiresAt){
        this.user = user;
        this.tokenHash = tokenHash;
        this.familyId = familyId;
        this.expiresAt = expiresAt;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }


    //Rotation: Stop the token
    public void rotateTo(RefreshToken next , Instant now){
        this.revokedAt = now;
        this.replacedBy = next.getId();
    }

    public UUID getId(){
        return id;
    }


    public User getUser(){
        return user;
    }

    public UUID getFamilyId(){
        return familyId;
    }

    public Instant getExpiresAt(){
        return expiresAt;
    }

    public Instant getRevokedAt(){
        return revokedAt;
    }

    public UUID getReplacedBy() {
        return replacedBy;
    }
}
