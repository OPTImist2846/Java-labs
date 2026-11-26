package com.example.fpvmaintenance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "maintenance")
public record MaintenanceProperties(long serviceIntervalMinutes) {

    public MaintenanceProperties {
        if (serviceIntervalMinutes < 1) {
            serviceIntervalMinutes = 600;
        }
    }
}
