package com.example.fpvfleet.maintenance.http;

import com.example.fpvfleet.maintenance.AirworthinessVerdict;
import com.example.fpvfleet.maintenance.MaintenanceSummary;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.util.List;

@HttpExchange("/internal/v1/maintenance")
public interface MaintenanceHttpApi {

    @GetExchange("/drones/{droneId}")
    MaintenanceSummary getStatus(@PathVariable Long droneId);

    @GetExchange("/drones/{droneId}/airworthiness")
    AirworthinessVerdict checkAirworthiness(@PathVariable Long droneId);

    @GetExchange("/service-due")
    List<MaintenanceSummary> listServiceDue();
}
