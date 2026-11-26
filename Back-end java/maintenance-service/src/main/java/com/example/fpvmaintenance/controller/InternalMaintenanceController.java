package com.example.fpvmaintenance.controller;

import com.example.fpvmaintenance.dto.AirworthinessDto;
import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.service.MaintenanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/internal/v1/maintenance")
@RequiredArgsConstructor
public class InternalMaintenanceController {

    private final MaintenanceService maintenanceService;

    @GetMapping("/drones/{droneId}")
    public ResponseEntity<MaintenanceStatusDto> getStatus(@PathVariable Long droneId) {
        return ResponseEntity.ok(maintenanceService.getByDroneId(droneId));
    }

    @GetMapping("/drones/{droneId}/airworthiness")
    public ResponseEntity<AirworthinessDto> checkAirworthiness(@PathVariable Long droneId) {
        return ResponseEntity.ok(maintenanceService.checkAirworthiness(droneId));
    }

    @GetMapping("/service-due")
    public ResponseEntity<List<MaintenanceStatusDto>> listServiceDue() {
        return ResponseEntity.ok(maintenanceService.findServiceDue());
    }
}
