package com.example.fpvmaintenance.reminder;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "maintenance.reminder")
public record ReminderProperties(String instanceId) {

    public ReminderProperties {
        if (instanceId == null || instanceId.isBlank()) {
            instanceId = "maintenance";
        }
    }
}
