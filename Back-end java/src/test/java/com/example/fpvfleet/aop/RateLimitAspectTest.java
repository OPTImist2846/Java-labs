package com.example.fpvfleet.aop;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.exception.RateLimitExceededException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.lang.annotation.Annotation;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RateLimitAspectTest {

    private static final RateLimited THREE_PER_MINUTE = rateLimited(3, 60);

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private Signature signature;

    @Mock
    private AuthenticatedUser authenticatedUser;

    private MutableClock clock;
    private RateLimitAspect aspect;

    @BeforeEach
    void setUp() throws Throwable {
        clock = new MutableClock(Instant.parse("2026-11-19T10:00:00Z"));
        aspect = new RateLimitAspect(authenticatedUser, clock);
        given(joinPoint.getSignature()).willReturn(signature);
        given(signature.toShortString()).willReturn("FlightLogService.createLog(..)");
        given(authenticatedUser.username()).willReturn("pilot");
        given(joinPoint.proceed()).willReturn("created");
    }

    @Test
    void limit_callsWithinLimit_proceedAndReturnTargetResult() throws Throwable {
        Object first = aspect.limit(joinPoint, THREE_PER_MINUTE);
        Object second = aspect.limit(joinPoint, THREE_PER_MINUTE);
        Object third = aspect.limit(joinPoint, THREE_PER_MINUTE);

        assertThat(first).isEqualTo("created");
        assertThat(second).isEqualTo("created");
        assertThat(third).isEqualTo("created");
        then(joinPoint).should(times(3)).proceed();
    }

    @Test
    void limit_callOverLimit_throwsWithRetryAfterAndDoesNotProceed() throws Throwable {
        callTimes(3);
        clock.advance(Duration.ofSeconds(20));

        assertThatThrownBy(() -> aspect.limit(joinPoint, THREE_PER_MINUTE))
                .isInstanceOf(RateLimitExceededException.class)
                .extracting(e -> ((RateLimitExceededException) e).getRetryAfterSeconds())
                .isEqualTo(40L);

        then(joinPoint).should(times(3)).proceed();
    }

    @Test
    void limit_afterWindowPasses_allowsCallsAgain() throws Throwable {
        callTimes(3);
        clock.advance(Duration.ofSeconds(60));

        Object result = aspect.limit(joinPoint, THREE_PER_MINUTE);

        assertThat(result).isEqualTo("created");
        then(joinPoint).should(times(4)).proceed();
    }

    @Test
    void limit_slidingWindow_freesOnlyExpiredSlots() throws Throwable {
        aspect.limit(joinPoint, THREE_PER_MINUTE);
        clock.advance(Duration.ofSeconds(30));
        aspect.limit(joinPoint, THREE_PER_MINUTE);
        aspect.limit(joinPoint, THREE_PER_MINUTE);
        clock.advance(Duration.ofSeconds(31));

        aspect.limit(joinPoint, THREE_PER_MINUTE);

        assertThatThrownBy(() -> aspect.limit(joinPoint, THREE_PER_MINUTE))
                .isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void limit_differentUsers_haveSeparateQuotas() throws Throwable {
        callTimes(3);
        given(authenticatedUser.username()).willReturn("admin");

        Object result = aspect.limit(joinPoint, THREE_PER_MINUTE);

        assertThat(result).isEqualTo("created");
    }

    @Test
    void limit_differentMethods_haveSeparateQuotas() throws Throwable {
        callTimes(3);
        given(signature.toShortString()).willReturn("DroneService.createDrone(..)");

        Object result = aspect.limit(joinPoint, THREE_PER_MINUTE);

        assertThat(result).isEqualTo("created");
    }

    @Test
    void limit_targetThrows_exceptionPropagatesAndCallIsCounted() throws Throwable {
        given(joinPoint.proceed()).willThrow(new IllegalArgumentException("invalid"));

        assertThatThrownBy(() -> aspect.limit(joinPoint, rateLimited(1, 60)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> aspect.limit(joinPoint, rateLimited(1, 60)))
                .isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void limit_invalidAnnotationValues_throwsWithoutProceeding() throws Throwable {
        assertThatThrownBy(() -> aspect.limit(joinPoint, rateLimited(0, 60)))
                .isInstanceOf(IllegalStateException.class);

        then(joinPoint).should(never()).proceed();
    }

    private void callTimes(int count) throws Throwable {
        for (int i = 0; i < count; i++) {
            aspect.limit(joinPoint, THREE_PER_MINUTE);
        }
    }

    private static RateLimited rateLimited(int maxCalls, long windowSeconds) {
        return new RateLimited() {
            @Override
            public int maxCalls() {
                return maxCalls;
            }

            @Override
            public long windowSeconds() {
                return windowSeconds;
            }

            @Override
            public Class<? extends Annotation> annotationType() {
                return RateLimited.class;
            }
        };
    }
}
