package com.example.fpvmaintenance.controller;

import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.service.MaintenanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/maintenance/drones")
@RequiredArgsConstructor
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    @GetMapping
    public ResponseEntity<List<MaintenanceStatusDto>> getAll() {
        return ResponseEntity.ok(maintenanceService.getAll());
    }

    @GetMapping("/{droneId}")
    public ResponseEntity<MaintenanceStatusDto> getByDroneId(@PathVariable Long droneId) {
        return ResponseEntity.ok(maintenanceService.getByDroneId(droneId));
    }

    @PostMapping("/{droneId}/service")
    public ResponseEntity<MaintenanceStatusDto> markServiced(@PathVariable Long droneId) {
        return ResponseEntity.ok(maintenanceService.markServiced(droneId));
    }
}
