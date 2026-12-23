package com.documind.service;

import com.documind.config.ChatProperties;
import com.documind.exception.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Limits the questions of each user in any 60 seconds. Counts in memory, so with several backend
 * instances each would allow the full limit.
 */
@Component
public class ChatRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final int limit;
    private final Clock clock;
    private final Map<UUID, Deque<Instant>> recentQuestions = new HashMap<>();

    public ChatRateLimiter(ChatProperties properties, Clock clock) {
        this.limit = properties.questionsPerMinute();
        this.clock = clock;
    }

    /** Counts one question, or refuses it. Refused questions do not count. */
    public synchronized void countQuestion(UUID userId) {
        Instant now = clock.instant();
        Instant windowStart = now.minus(WINDOW);
        // Also forgets idle users, so the map holds only those active in the last minute.
        recentQuestions.values().removeIf(times -> !times.getLast().isAfter(windowStart));

        Deque<Instant> times = recentQuestions.computeIfAbsent(userId, id -> new ArrayDeque<>());
        while (!times.isEmpty() && !times.getFirst().isAfter(windowStart)) {
            times.removeFirst();
        }
        if (times.size() >= limit) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "You have asked many questions in a short time. Please wait a minute and try again.");
        }
        times.addLast(now);
    }
}
