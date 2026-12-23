package com.documind.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** HS256 needs a secret of at least 256 bits. */
@Validated
@ConfigurationProperties("documind.jwt")
public record JwtProperties(@NotNull @Size(min = 32) String secret, @NotNull Duration ttl) {

    /** Keeps the secret out of logs. */
    @Override
    public String toString() {
        return "JwtProperties[ttl=" + ttl + "]";
    }
}
