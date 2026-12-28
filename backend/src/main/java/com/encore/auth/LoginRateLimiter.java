package com.encore.auth;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;

import com.encore.common.config.EncoreProperties;
import com.encore.common.error.TooManyRequestsException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;

@Component
public class LoginRateLimiter {

    private final int capacity;
    private final Duration period;

    private final Cache<String, Bucket> buckets;

    public LoginRateLimiter(EncoreProperties props){
        this.capacity = props.rateLimit().login().capacity();
        this.period = props.rateLimit().login().period();
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(period)
                .maximumSize(100_000)
                .build();
    }

    // Call Before Login. Bucket empty = 429
    public void check(String clientIp, String email){
        // Normalized email: "A@X.com" || "a@x.com" only one bucket
        String key = clientIp + "|" + AuthService.normalizeEmail(email);

        Bucket bucket = buckets.get(key, k -> newBucket());

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if(!probe.isConsumed()){
            long waitSeconds = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill() + 999_999_999L));
            throw new TooManyRequestsException("Too many login attempts. Try again later.", waitSeconds);
        }
    }

    private Bucket newBucket(){
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillGreedy(capacity, period)
                .build();

        return Bucket.builder().addLimit(limit).build();
    }
}
