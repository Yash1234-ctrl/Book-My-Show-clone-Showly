package com.showly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.showly.exception.RateLimitExceededException;
import org.junit.jupiter.api.Test;

class HoldRateLimiterTest {

    @Test
    void appliesTenRequestsPerMinutePerUser() {
        HoldRateLimiter limiter = new HoldRateLimiter();
        for (int request = 0; request < 10; request++) {
            limiter.checkLimit("user-1");
        }

        assertThatThrownBy(() -> limiter.checkLimit("user-1"))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(exception -> assertThat(
                        ((RateLimitExceededException) exception).getRetryAfterSeconds()).isPositive());
        limiter.checkLimit("user-2");
    }
}
