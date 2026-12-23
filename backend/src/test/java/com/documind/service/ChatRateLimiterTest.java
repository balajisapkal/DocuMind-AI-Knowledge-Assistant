package com.documind.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.documind.config.ChatProperties;
import com.documind.exception.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ChatRateLimiterTest {

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID USER = UUID.randomUUID();

    private final Clock clock = mock(Clock.class);
    private final ChatRateLimiter limiter = new ChatRateLimiter(new ChatProperties(2), clock);

    @BeforeEach
    void setUp() {
        at(0);
    }

    @Test
    void countQuestion_overLimit_isRefused() {
        limiter.countQuestion(USER);
        limiter.countQuestion(USER);

        assertRefused();
    }

    @Test
    void countQuestion_otherUser_hasTheirOwnLimit() {
        limiter.countQuestion(USER);
        limiter.countQuestion(USER);

        assertThatCode(() -> limiter.countQuestion(UUID.randomUUID())).doesNotThrowAnyException();
    }

    @Test
    void countQuestion_afterAMinute_isAllowedOneByOne() {
        limiter.countQuestion(USER);
        at(30);
        limiter.countQuestion(USER);
        at(59);
        assertRefused();

        at(60);
        limiter.countQuestion(USER);
        assertRefused();
    }

    private void at(long seconds) {
        when(clock.instant()).thenReturn(START.plusSeconds(seconds));
    }

    private void assertRefused() {
        assertThatThrownBy(() -> limiter.countQuestion(USER))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus())
                            .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(ex.getCode()).isEqualTo("RATE_LIMITED");
                });
    }
}
