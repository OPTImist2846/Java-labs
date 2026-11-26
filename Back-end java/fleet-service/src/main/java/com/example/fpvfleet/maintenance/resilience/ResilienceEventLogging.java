package com.example.fpvfleet.maintenance.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import io.github.resilience4j.retry.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class ResilienceEventLogging {

    @Bean
    public RegistryEventConsumer<Retry> retryEventLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<Retry> event) {
                Retry retry = event.getAddedEntry();
                retry.getEventPublisher()
                        .onRetry(e -> log.warn("RETRY {}: повторна спроба {} через {} мс, причина: {}",
                                e.getName(), e.getNumberOfRetryAttempts(), e.getWaitInterval().toMillis(),
                                e.getLastThrowable().getMessage()))
                        .onError(e -> log.error("RETRY {}: усі {} спроби невдалі: {}",
                                e.getName(), e.getNumberOfRetryAttempts(), e.getLastThrowable().getMessage()))
                        .onSuccess(e -> log.info("RETRY {}: успіх після {} повторних спроб",
                                e.getName(), e.getNumberOfRetryAttempts()));
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<Retry> event) {
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<Retry> event) {
            }
        };
    }

    @Bean
    public RegistryEventConsumer<CircuitBreaker> circuitBreakerEventLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<CircuitBreaker> event) {
                CircuitBreaker circuitBreaker = event.getAddedEntry();
                circuitBreaker.getEventPublisher()
                        .onStateTransition(e -> log.warn("CIRCUIT BREAKER {}: стан змінено з {} на {}",
                                e.getCircuitBreakerName(), e.getStateTransition().getFromState(),
                                e.getStateTransition().getToState()))
                        .onCallNotPermitted(e -> log.warn("CIRCUIT BREAKER {}: виклик відхилено, вимикач розімкнено",
                                e.getCircuitBreakerName()));
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<CircuitBreaker> event) {
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<CircuitBreaker> event) {
            }
        };
    }
}
