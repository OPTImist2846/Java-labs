package com.example.fpvfleet.aop;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.exception.RateLimitExceededException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Aspect
@Component
@Order(RateLimitAspect.ORDER)
@RequiredArgsConstructor
public class RateLimitAspect {

    public static final int ORDER = 300;

    private final AuthenticatedUser authenticatedUser;
    private final Clock clock;
    private final Map<String, Deque<Instant>> callHistory = new ConcurrentHashMap<>();

    @Around("@annotation(rateLimited)")
    public Object limit(ProceedingJoinPoint joinPoint, RateLimited rateLimited) throws Throwable {
        if (rateLimited.maxCalls() <= 0 || rateLimited.windowSeconds() <= 0) {
            throw new IllegalStateException("@RateLimited потребує додатних maxCalls і windowSeconds");
        }
        String key = authenticatedUser.username() + "|" + joinPoint.getSignature().toShortString();
        Duration window = Duration.ofSeconds(rateLimited.windowSeconds());
        Instant now = clock.instant();
        Deque<Instant> history = callHistory.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (history) {
            while (!history.isEmpty() && !history.peekFirst().isAfter(now.minus(window))) {
                history.pollFirst();
            }
            if (history.size() >= rateLimited.maxCalls()) {
                long retryAfter = retryAfterSeconds(history.peekFirst().plus(window), now);
                log.warn("RATE LIMIT {} перевищив {} викликів за {} с", key, rateLimited.maxCalls(), rateLimited.windowSeconds());
                throw new RateLimitExceededException(retryAfter);
            }
            history.addLast(now);
        }
        return joinPoint.proceed();
    }

    private static long retryAfterSeconds(Instant freeAt, Instant now) {
        long millis = Duration.between(now, freeAt).toMillis();
        return Math.max(1, (millis + 999) / 1000);
    }
}
