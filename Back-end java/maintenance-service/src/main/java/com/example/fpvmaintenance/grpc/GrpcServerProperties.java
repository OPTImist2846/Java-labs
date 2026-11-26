package com.example.fpvmaintenance.grpc;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "maintenance.grpc.server")
public record GrpcServerProperties(boolean enabled, int port) {

    public GrpcServerProperties {
        if (port < 0) {
            port = 9092;
        }
    }
}
