package com.example.fpvfleet.maintenance;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "maintenance.client")
public record MaintenanceClientProperties(
        Transport transport,
        Http http,
        Grpc grpc) {

    public enum Transport {
        HTTP,
        GRPC
    }

    public record Http(String baseUrl, Duration connectTimeout, Duration readTimeout) {
    }

    public record Grpc(String target, Duration deadline) {
    }
}
