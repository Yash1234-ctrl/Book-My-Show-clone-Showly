package com.showly.service;

import com.showly.exception.RateLimitExceededException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class HoldRateLimiter {

    private static final int MAX_REQUESTS = 10;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final Duration UNUSED_BUCKET_LIFETIME = Duration.ofMinutes(30);
    private final ConcurrentHashMap<String, UserWindow> windows = new ConcurrentHashMap<>();

    public void checkLimit(String userId) {
        Instant now = Instant.now();
        windows.compute(userId, (key, existing) -> {
            UserWindow window = existing == null ? new UserWindow() : existing;
            Instant retryAt = window.tryAcquire(now);
            if (retryAt != null) {
                long retryAfter = Math.max(1, Duration.between(now, retryAt).toSeconds() + 1);
                throw new RateLimitExceededException(retryAfter);
            }
            return window;
        });
    }

    @Scheduled(fixedRate = 300_000)
    public void removeInactiveWindows() {
        Instant inactiveBefore = Instant.now().minus(UNUSED_BUCKET_LIFETIME);
        windows.forEach((userId, window) -> {
            windows.computeIfPresent(userId, (key, current) ->
                    current == window && current.isInactive(inactiveBefore) ? null : current);
        });
    }

    private static final class UserWindow {
        private final ArrayDeque<Instant> requests = new ArrayDeque<>();
        private Instant lastAccess = Instant.now();

        synchronized Instant tryAcquire(Instant now) {
            Instant cutoff = now.minus(WINDOW);
            while (!requests.isEmpty() && !requests.peekFirst().isAfter(cutoff)) {
                requests.removeFirst();
            }
            lastAccess = now;
            if (requests.size() >= MAX_REQUESTS) {
                return requests.peekFirst().plus(WINDOW);
            }
            requests.addLast(now);
            return null;
        }

        synchronized boolean isInactive(Instant before) {
            return lastAccess.isBefore(before);
        }
    }
}
