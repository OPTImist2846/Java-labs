package com.example.fpvmaintenance.grpc;

import com.example.fpvmaintenance.service.MaintenanceService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(GrpcServerProperties.class)
@ConditionalOnProperty(prefix = "maintenance.grpc.server", name = "enabled", havingValue = "true")
public class GrpcServerConfig {

    @Bean
    public GrpcServerLifecycle grpcServerLifecycle(GrpcServerProperties properties, MaintenanceService maintenanceService) {
        return new GrpcServerLifecycle(properties.port(), new MaintenanceGrpcService(maintenanceService));
    }
}
