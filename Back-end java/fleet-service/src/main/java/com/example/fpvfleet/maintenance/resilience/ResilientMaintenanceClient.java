package com.example.fpvfleet.maintenance.resilience;

import com.example.fpvfleet.maintenance.AirworthinessVerdict;
import com.example.fpvfleet.maintenance.MaintenanceCircuitOpenException;
import com.example.fpvfleet.maintenance.MaintenanceClient;
import com.example.fpvfleet.maintenance.MaintenanceSummary;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Primary
public class ResilientMaintenanceClient implements MaintenanceClient {

    public static final String INSTANCE = "maintenance";

    private final MaintenanceClient delegate;

    public ResilientMaintenanceClient(@Qualifier("maintenanceClient") MaintenanceClient delegate) {
        this.delegate = delegate;
    }

    @Override
    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "statusRejected")
    public MaintenanceSummary findStatus(Long droneId) {
        return delegate.findStatus(droneId);
    }

    @Override
    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "checkRejected")
    public AirworthinessVerdict check(Long droneId) {
        return delegate.check(droneId);
    }

    @Override
    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "serviceDueRejected")
    public List<MaintenanceSummary> findDueForService() {
        return delegate.findDueForService();
    }

    private MaintenanceSummary statusRejected(Long droneId, CallNotPermittedException rejected) {
        throw new MaintenanceCircuitOpenException(rejected.getCausingCircuitBreakerName(), rejected);
    }

    private AirworthinessVerdict checkRejected(Long droneId, CallNotPermittedException rejected) {
        throw new MaintenanceCircuitOpenException(rejected.getCausingCircuitBreakerName(), rejected);
    }

    private List<MaintenanceSummary> serviceDueRejected(CallNotPermittedException rejected) {
        throw new MaintenanceCircuitOpenException(rejected.getCausingCircuitBreakerName(), rejected);
    }
}
