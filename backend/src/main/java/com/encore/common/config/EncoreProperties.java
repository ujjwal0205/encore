package com.encore.common.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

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
    @Valid @NotNull Hold hold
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
}
