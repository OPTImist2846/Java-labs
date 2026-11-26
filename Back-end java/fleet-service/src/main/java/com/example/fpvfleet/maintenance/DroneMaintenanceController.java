package com.example.fpvfleet.maintenance;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/drones")
@RequiredArgsConstructor
public class DroneMaintenanceController {

    private final DroneMaintenanceService droneMaintenanceService;

    @GetMapping("/{id}/maintenance")
    public ResponseEntity<MaintenanceSummary> getMaintenance(@PathVariable Long id) {
        return ResponseEntity.ok(droneMaintenanceService.getMaintenance(id));
    }

    @GetMapping("/service-due")
    public ResponseEntity<List<MaintenanceSummary>> getDronesDueForService() {
        return ResponseEntity.ok(droneMaintenanceService.getDronesDueForService());
    }
}
