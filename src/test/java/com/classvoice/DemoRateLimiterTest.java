package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;

import com.classvoice.demo.DemoRateLimiter;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** S-15: the limiter on its own, with a clock the test controls. No Spring needed. */
class DemoRateLimiterTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void anyRequestIsLimitedPerMinuteAndFreesUpAfterTheWindow() {
        AtomicLong clock = new AtomicLong(0);
        DemoRateLimiter limiter = new DemoRateLimiter(3, 100, 100, clock::get);
        for (int i = 0; i < 3; i++) {
            assertThat(limiter.allow("1.1.1.1", "GET", "/demo")).isTrue();
        }
        assertThat(limiter.allow("1.1.1.1", "GET", "/demo")).isFalse();
        assertThat(limiter.allow("2.2.2.2", "GET", "/demo")).isTrue();
        clock.addAndGet(61 * SECOND);
        assertThat(limiter.allow("1.1.1.1", "GET", "/demo")).isTrue();
    }

    @Test
    void postsHaveTheirOwnLimit() {
        AtomicLong clock = new AtomicLong(0);
        DemoRateLimiter limiter = new DemoRateLimiter(100, 2, 100, clock::get);
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/feedback/ABC/submit")).isTrue();
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/feedback/ABC/submit")).isTrue();
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/feedback/ABC/submit")).isFalse();
        assertThat(limiter.allow("1.1.1.1", "GET", "/demo")).isTrue();
    }

    @Test
    void newSessionsAreLimitedPerHour() {
        AtomicLong clock = new AtomicLong(0);
        DemoRateLimiter limiter = new DemoRateLimiter(100, 100, 2, clock::get);
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/teacher/sessions")).isTrue();
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/teacher/sessions")).isTrue();
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/teacher/sessions")).isFalse();
        clock.addAndGet(30 * 60 * SECOND);
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/teacher/sessions")).isFalse();
        clock.addAndGet(31 * 60 * SECOND);
        assertThat(limiter.allow("1.1.1.1", "POST", "/demo/teacher/sessions")).isTrue();
    }
}
