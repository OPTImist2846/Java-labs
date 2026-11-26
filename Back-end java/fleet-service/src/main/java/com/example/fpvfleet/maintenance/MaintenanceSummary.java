package com.example.fpvfleet.maintenance;

public record MaintenanceSummary(
        Long droneId,
        String droneName,
        String state,
        long totalFlightMinutes,
        long minutesSinceService,
        int flightsSinceService,
        long minutesUntilService,
        boolean serviceDue,
        String lastServicedAt) {
}
