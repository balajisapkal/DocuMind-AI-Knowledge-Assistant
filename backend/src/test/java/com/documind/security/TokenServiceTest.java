package com.documind.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.documind.config.JwtProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

class TokenServiceTest {

    private static final JwtProperties PROPERTIES =
            new JwtProperties("test-jwt-secret-that-is-long-enough-123", Duration.ofHours(1));

    private final JwtConfig config = new JwtConfig();

    @Test
    void issue_validToken_carriesOnlyTheUserIdAndLastsOneHour() {
        UUID userId = UUID.randomUUID();

        TokenService.IssuedToken token = serviceAt(Instant.now(), PROPERTIES).issue(userId);
        Jwt decoded = config.jwtDecoder(PROPERTIES).decode(token.value());

        assertThat(token.expiresInSeconds()).isEqualTo(3600);
        assertThat(decoded.getSubject()).isEqualTo(userId.toString());
        assertThat(decoded.getClaims()).containsOnlyKeys("iss", "sub", "iat", "exp");
        assertThat(Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt())).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void decode_expiredToken_isRejected() {
        String token = serviceAt(Instant.now().minus(Duration.ofHours(2)), PROPERTIES).issue(UUID.randomUUID()).value();

        assertThatThrownBy(() -> config.jwtDecoder(PROPERTIES).decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void decode_tokenSignedWithAnotherSecret_isRejected() {
        JwtProperties other = new JwtProperties("another-secret-that-is-long-enough-456", Duration.ofHours(1));
        String token = serviceAt(Instant.now(), other).issue(UUID.randomUUID()).value();

        assertThatThrownBy(() -> config.jwtDecoder(PROPERTIES).decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void properties_toString_hidesTheSecret() {
        assertThat(PROPERTIES.toString()).doesNotContain(PROPERTIES.secret());
    }

    private TokenService serviceAt(Instant now, JwtProperties properties) {
        return new TokenService(config.jwtEncoder(properties), properties, Clock.fixed(now, ZoneOffset.UTC));
    }
}
