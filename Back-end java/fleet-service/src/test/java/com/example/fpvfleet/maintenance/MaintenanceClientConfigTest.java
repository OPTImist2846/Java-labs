package com.example.fpvfleet.maintenance;

import com.example.fpvfleet.maintenance.grpc.GrpcMaintenanceAdapter;
import com.example.fpvfleet.maintenance.http.HttpMaintenanceAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class MaintenanceClientConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(MaintenanceClientConfig.class)
            .withPropertyValues(
                    "maintenance.client.http.base-url=http://localhost:8082",
                    "maintenance.client.http.connect-timeout=2s",
                    "maintenance.client.http.read-timeout=3s",
                    "maintenance.client.grpc.target=localhost:9092",
                    "maintenance.client.grpc.deadline=2s");

    @Test
    void transportHttp_createsHttpAdapterForAllPorts() {
        runner.withPropertyValues("maintenance.client.transport=http").run(context -> {
            assertThat(context).hasSingleBean(MaintenanceClient.class);
            assertThat(context.getBean(MaintenanceStatusLookup.class)).isInstanceOf(HttpMaintenanceAdapter.class);
            assertThat(context.getBean(AirworthinessCheck.class)).isInstanceOf(HttpMaintenanceAdapter.class);
            assertThat(context.getBean(ServiceDueLookup.class)).isInstanceOf(HttpMaintenanceAdapter.class);
        });
    }

    @Test
    void transportGrpc_createsGrpcAdapter() {
        runner.withPropertyValues("maintenance.client.transport=grpc").run(context ->
                assertThat(context.getBean(MaintenanceClient.class)).isInstanceOf(GrpcMaintenanceAdapter.class));
    }

    @Test
    void unknownTransport_failsAtStartup() {
        runner.withPropertyValues("maintenance.client.transport=soap").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContainingAll("Transport", "soap");
        });
    }

    @Test
    void missingTransport_failsAtStartup() {
        runner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("maintenance.client.transport");
        });
    }

    @Test
    void missingHttpSettings_failsAtStartup() {
        new ApplicationContextRunner()
                .withUserConfiguration(MaintenanceClientConfig.class)
                .withPropertyValues("maintenance.client.transport=http")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("maintenance.client.http");
                });
    }
}
