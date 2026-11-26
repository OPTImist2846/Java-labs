package com.example.fpvfleet.scheduling;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fleet.scheduling")
public record SchedulingProperties(
        String timeZone,
        String auditCleanupCron,
        String auditDeepCleanupCron,
        int flightStatsIntervalMinutes) {

    public SchedulingProperties {
        if (timeZone == null || timeZone.isBlank()) {
            timeZone = "Europe/Kyiv";
        }
        if (auditCleanupCron == null || auditCleanupCron.isBlank()) {
            auditCleanupCron = "0 0 3 * * ?";
        }
        if (auditDeepCleanupCron == null || auditDeepCleanupCron.isBlank()) {
            auditDeepCleanupCron = "0 30 3 1 * ?";
        }
        if (flightStatsIntervalMinutes < 1) {
            flightStatsIntervalMinutes = 60;
        }
    }
}
