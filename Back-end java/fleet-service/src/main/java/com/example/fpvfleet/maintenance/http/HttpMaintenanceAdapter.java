package com.example.fpvfleet.maintenance.http;

import com.example.fpvfleet.maintenance.AirworthinessVerdict;
import com.example.fpvfleet.maintenance.MaintenanceClient;
import com.example.fpvfleet.maintenance.MaintenanceDataNotFoundException;
import com.example.fpvfleet.maintenance.MaintenanceSummary;
import com.example.fpvfleet.maintenance.MaintenanceUnavailableException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.function.Supplier;

public class HttpMaintenanceAdapter implements MaintenanceClient {

    private final MaintenanceHttpApi api;

    public HttpMaintenanceAdapter(MaintenanceHttpApi api) {
        this.api = api;
    }

    @Override
    public MaintenanceSummary findStatus(Long droneId) {
        return call(droneId, () -> api.getStatus(droneId));
    }

    @Override
    public AirworthinessVerdict check(Long droneId) {
        return call(droneId, () -> api.checkAirworthiness(droneId));
    }

    @Override
    public List<MaintenanceSummary> findDueForService() {
        return call(null, api::listServiceDue);
    }

    private <T> T call(Long droneId, Supplier<T> request) {
        try {
            return request.get();
        } catch (HttpClientErrorException.NotFound e) {
            throw new MaintenanceDataNotFoundException(droneId);
        } catch (RestClientException e) {
            throw new MaintenanceUnavailableException("Сервіс обслуговування недоступний по HTTP: " + e.getMessage(), e);
        }
    }
}
