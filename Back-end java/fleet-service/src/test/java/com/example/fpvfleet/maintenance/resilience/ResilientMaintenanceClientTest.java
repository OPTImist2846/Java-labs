package com.example.fpvfleet.maintenance.resilience;

import com.example.fpvfleet.maintenance.AirworthinessVerdict;
import com.example.fpvfleet.maintenance.MaintenanceCircuitOpenException;
import com.example.fpvfleet.maintenance.MaintenanceClient;
import com.example.fpvfleet.maintenance.MaintenanceDataNotFoundException;
import com.example.fpvfleet.maintenance.MaintenanceSummary;
import com.example.fpvfleet.maintenance.MaintenanceUnavailableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.springboot.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import io.github.resilience4j.springboot.retry.autoconfigure.RetryAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class ResilientMaintenanceClientTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    AopAutoConfiguration.class, RetryAutoConfiguration.class, CircuitBreakerAutoConfiguration.class))
            .withUserConfiguration(ResilienceEventLogging.class)
            .withBean("maintenanceClient", ScriptedClient.class, ScriptedClient::new)
            .withBean(ResilientMaintenanceClient.class)
            .withPropertyValues(
                    "resilience4j.retry.instances.maintenance.max-attempts=3",
                    "resilience4j.retry.instances.maintenance.wait-duration=10ms",
                    "resilience4j.retry.instances.maintenance.retry-exceptions[0]=com.example.fpvfleet.maintenance.MaintenanceUnavailableException",
                    "resilience4j.retry.instances.maintenance.ignore-exceptions[0]=com.example.fpvfleet.maintenance.MaintenanceDataNotFoundException",
                    "resilience4j.retry.instances.maintenance.ignore-exceptions[1]=com.example.fpvfleet.maintenance.MaintenanceCircuitOpenException",
                    "resilience4j.circuitbreaker.instances.maintenance.sliding-window-type=COUNT_BASED",
                    "resilience4j.circuitbreaker.instances.maintenance.sliding-window-size=10",
                    "resilience4j.circuitbreaker.instances.maintenance.minimum-number-of-calls=4",
                    "resilience4j.circuitbreaker.instances.maintenance.failure-rate-threshold=50",
                    "resilience4j.circuitbreaker.instances.maintenance.wait-duration-in-open-state=300ms",
                    "resilience4j.circuitbreaker.instances.maintenance.permitted-number-of-calls-in-half-open-state=2",
                    "resilience4j.circuitbreaker.instances.maintenance.automatic-transition-from-open-to-half-open-enabled=true",
                    "resilience4j.circuitbreaker.instances.maintenance.record-exceptions[0]=com.example.fpvfleet.maintenance.MaintenanceUnavailableException",
                    "resilience4j.circuitbreaker.instances.maintenance.ignore-exceptions[0]=com.example.fpvfleet.maintenance.MaintenanceDataNotFoundException");

    @Test
    void transientFailure_isRetriedUntilSuccess() {
        runner.run(context -> {
            ScriptedClient delegate = context.getBean(ScriptedClient.class);
            delegate.script(unavailable(), unavailable(), ok());

            MaintenanceSummary result = context.getBean(MaintenanceClient.class).findStatus(1L);

            assertThat(result.droneId()).isEqualTo(1L);
            assertThat(delegate.calls()).isEqualTo(3);
        });
    }

    @Test
    void notFound_isNotRetriedAndIsNotAFailureForCircuitBreaker() {
        runner.run(context -> {
            ScriptedClient delegate = context.getBean(ScriptedClient.class);
            for (int i = 0; i < 6; i++) {
                delegate.script(notFound());
                assertThatThrownBy(() -> context.getBean(MaintenanceClient.class).findStatus(9L))
                        .isInstanceOf(MaintenanceDataNotFoundException.class);
            }

            assertThat(delegate.calls()).isEqualTo(6);
            assertThat(breaker(context).getState()).isEqualTo(CircuitBreaker.State.CLOSED);
            assertThat(breaker(context).getMetrics().getNumberOfFailedCalls()).isZero();
        });
    }

    @Test
    void repeatedFailures_openCircuitAndRejectWithoutCallingService() {
        runner.run(context -> {
            ScriptedClient delegate = context.getBean(ScriptedClient.class);
            MaintenanceClient client = context.getBean(MaintenanceClient.class);
            delegate.failAlways();

            assertThatThrownBy(() -> client.check(1L)).isInstanceOf(MaintenanceUnavailableException.class);
            assertThat(delegate.calls()).isEqualTo(3);
            assertThatThrownBy(() -> client.check(1L))
                    .isInstanceOfAny(MaintenanceUnavailableException.class, MaintenanceCircuitOpenException.class);
            int callsBeforeOpen = delegate.calls();

            assertThat(breaker(context).getState()).isEqualTo(CircuitBreaker.State.OPEN);
            assertThatThrownBy(() -> client.check(1L))
                    .isInstanceOf(MaintenanceCircuitOpenException.class)
                    .hasMessageContaining("розімкнено");
            assertThat(delegate.calls()).isEqualTo(callsBeforeOpen);
        });
    }

    @Test
    void afterWaitDuration_successfulProbeCallsCloseCircuit() {
        runner.run(context -> {
            ScriptedClient delegate = context.getBean(ScriptedClient.class);
            MaintenanceClient client = context.getBean(MaintenanceClient.class);
            delegate.failAlways();
            assertThatThrownBy(() -> client.findDueForService()).isInstanceOf(MaintenanceUnavailableException.class);
            assertThatThrownBy(() -> client.findDueForService())
                    .isInstanceOfAny(MaintenanceUnavailableException.class, MaintenanceCircuitOpenException.class);
            assertThat(breaker(context).getState()).isEqualTo(CircuitBreaker.State.OPEN);

            await().atMost(java.time.Duration.ofSeconds(3))
                    .until(() -> breaker(context).getState() == CircuitBreaker.State.HALF_OPEN);
            delegate.recover();
            client.findDueForService();
            client.findDueForService();

            assertThat(breaker(context).getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        });
    }

    private static CircuitBreaker breaker(org.springframework.context.ApplicationContext context) {
        return context.getBean(CircuitBreakerRegistry.class).circuitBreaker(ResilientMaintenanceClient.INSTANCE);
    }

    private static RuntimeException unavailable() {
        return new MaintenanceUnavailableException("недоступний", new RuntimeException());
    }

    private static RuntimeException notFound() {
        return new MaintenanceDataNotFoundException(9L);
    }

    private static RuntimeException ok() {
        return null;
    }

    static class ScriptedClient implements MaintenanceClient {

        private final Deque<RuntimeException> script = new ArrayDeque<>();
        private final AtomicInteger calls = new AtomicInteger();
        private volatile boolean failAlways;

        void script(RuntimeException... outcomes) {
            for (RuntimeException outcome : outcomes) {
                script.add(outcome == null ? new OkMarker() : outcome);
            }
        }

        void failAlways() {
            failAlways = true;
        }

        void recover() {
            failAlways = false;
            script.clear();
        }

        int calls() {
            return calls.get();
        }

        @Override
        public MaintenanceSummary findStatus(Long droneId) {
            next();
            return new MaintenanceSummary(droneId, "Nazgul", "ACTIVE", 10, 10, 1, 590, false, null);
        }

        @Override
        public AirworthinessVerdict check(Long droneId) {
            next();
            return new AirworthinessVerdict(droneId, true, "ok");
        }

        @Override
        public List<MaintenanceSummary> findDueForService() {
            next();
            return List.of();
        }

        private void next() {
            calls.incrementAndGet();
            if (failAlways) {
                throw unavailable();
            }
            RuntimeException outcome = script.poll();
            if (outcome != null && !(outcome instanceof OkMarker)) {
                throw outcome;
            }
        }

        private static final class OkMarker extends RuntimeException {
        }
    }
}
