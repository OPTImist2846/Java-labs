package com.example.fpvmaintenance.dto;

import java.time.LocalDateTime;

public record MaintenanceStatusDto(
        Long droneId,
        String droneName,
        Long pilotId,
        String state,
        long totalFlightMinutes,
        long minutesSinceService,
        int flightsSinceService,
        long minutesUntilService,
        boolean serviceDue,
        LocalDateTime lastServicedAt,
        LocalDateTime registeredAt) {
}
