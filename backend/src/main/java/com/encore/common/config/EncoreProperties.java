package com.encore.common.config;

import java.time.Duration;
import java.util.Base64;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Encore ki saari custom settings, jo application.yaml ke 'encore:' section se aati hain.
 *
 * How it works->
 * - @ConfigurationProperties(prefix = 'encore'): 'encore.*' wali sari keys
 * is record ke fields mein bind hoti hain (encore.frontend-url -> frontendUrl).
 * -Record hai, isliye immutable hai. app chalte waqt config badal nhi sakta.
 * - Validated: startup pe validation chalti hai, Galat value = app start nhi hogi.
 *
 * Use kaise karein: kisi bhi Spring bean ke constructor mein
 * 'EncoreProperties props' maango, Spring de dega.
 */

@ConfigurationProperties(prefix = "encore")
@Validated
public record EncoreProperties(

    //@NotBlank: null, "" ya "   " ko allow nhi karta.
    @NotBlank String frontendUrl,

    // @Valid: nested record(Hold) ke andar ki validations bhi chalao.
    // Iske bina Hold ke andar ke @Min/@Max ignore ho jayenge!
    // @NotNull: 'hold': section hi missing ho to error.
    @Valid @NotNull Hold hold,

    // 'encore.jwt.*'
    @Valid @NotNull Jwt jwt,

    @Valid @NotNull Refresh refresh,

    // 'encore.rate-limit.*'
    @Valid @NotNull RateLimit rateLimit
){
    /**
     * Nested record: 'encore.hold.*' settings
     * Record ke andar record banana allowed hai. Ye automatically
     * 'static' hota hai, matlab bahar wala record ke object ke bina bhi
     * ban sakta hai
     */
    public record Hold(

        @NotNull Duration duration,

        // 1 se 10 ke beech hi allowed. 0 ya 50 likha toh app start nahi hogi.
        // 'int' primitive hai, isliye null ho hi nahi sakta (default 0 hota,
        // jo @Min(1) pakad lega)
        @Min(1) @Max(10) int maxSeats
    ){

    }

    /**
     * 'encore.jwt.*' settings;
     */
    public record Jwt(
        @NotBlank String secret,
        @NotBlank String issuer,
        @NotNull  Duration accessTokenTtl
    ){
        // Base64 text -> asli bytes
        public byte[] secretBytes(){
            return Base64.getDecoder().decode(secret);
        }

        @AssertTrue(message = "must be Base64 and at least 32 bytes")
        public boolean isSecretStrong(){
            if(secret == null){
                return true;
            }
            try {
                return secretBytes().length >= 32;
            } catch (IllegalArgumentException ex) {
                return false;
            }
        }
    }

    /**
     * 'encore.refresh.*' settings: refresh token and its cookie.
     */
    public record Refresh(
        @NotNull Duration tokenTtl,
        boolean cookieSecure
    ) {
    }

    /**
     * 'encore.rate-limit.*' settings.
     */
    public record RateLimit(@Valid @NotNull Login login) {

        public record Login(
            @Positive int capacity,
            @NotNull Duration period
        ) {
        }
    }
}
