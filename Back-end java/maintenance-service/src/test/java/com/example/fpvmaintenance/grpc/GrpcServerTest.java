package com.example.fpvmaintenance.grpc;

import com.example.fpvfleet.common.grpc.maintenance.Airworthiness;
import com.example.fpvfleet.common.grpc.maintenance.DroneRequest;
import com.example.fpvfleet.common.grpc.maintenance.MaintenanceQueryGrpc;
import com.example.fpvfleet.common.grpc.maintenance.MaintenanceStatus;
import com.example.fpvfleet.common.grpc.maintenance.ServiceDueList;
import com.example.fpvfleet.common.grpc.maintenance.ServiceDueRequest;
import com.example.fpvmaintenance.dto.AirworthinessDto;
import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.exception.MaintenanceRecordNotFoundException;
import com.example.fpvmaintenance.service.MaintenanceService;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class GrpcServerTest {

    @Mock
    private MaintenanceService maintenanceService;

    private GrpcServerLifecycle lifecycle;
    private ManagedChannel channel;
    private MaintenanceQueryGrpc.MaintenanceQueryBlockingStub stub;

    private final MaintenanceStatusDto status = new MaintenanceStatusDto(1L, "Nazgul", 3L, "ACTIVE", 700, 650, 20, 0,
            true, LocalDateTime.of(2026, 11, 1, 10, 0), LocalDateTime.of(2026, 10, 1, 10, 0));

    @BeforeEach
    void start() {
        lifecycle = new GrpcServerLifecycle(0, new MaintenanceGrpcService(maintenanceService));
        lifecycle.start();
        channel = ManagedChannelBuilder.forAddress("localhost", lifecycle.getPort()).usePlaintext().build();
        stub = MaintenanceQueryGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void stop() {
        channel.shutdownNow();
        lifecycle.stop();
    }

    @Test
    void lifecycle_startsOnConfiguredPortAndStops() {
        assertThat(lifecycle.isRunning()).isTrue();
        assertThat(lifecycle.getPort()).isPositive();

        lifecycle.stop();

        assertThat(lifecycle.isRunning()).isFalse();
        assertThat(lifecycle.getPort()).isEqualTo(-1);
    }

    @Test
    void getStatus_existingDrone_returnsStatusOverNetwork() {
        given(maintenanceService.getByDroneId(1L)).willReturn(status);

        MaintenanceStatus reply = stub.getStatus(DroneRequest.newBuilder().setDroneId(1L).build());

        assertThat(reply.getDroneName()).isEqualTo("Nazgul");
        assertThat(reply.getServiceDue()).isTrue();
        assertThat(reply.getLastServicedAt()).isEqualTo("2026-11-01T10:00");
    }

    @Test
    void getStatus_unknownDrone_returnsNotFoundStatus() {
        given(maintenanceService.getByDroneId(9L)).willThrow(new MaintenanceRecordNotFoundException(9L));

        assertThatThrownBy(() -> stub.getStatus(DroneRequest.newBuilder().setDroneId(9L).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND);
                    assertThat(e.getStatus().getDescription()).contains("9");
                });
    }

    @Test
    void checkAirworthiness_returnsVerdict() {
        given(maintenanceService.checkAirworthiness(1L)).willReturn(new AirworthinessDto(1L, false, "Потрібне ТО"));

        Airworthiness reply = stub.checkAirworthiness(DroneRequest.newBuilder().setDroneId(1L).build());

        assertThat(reply.getAirworthy()).isFalse();
        assertThat(reply.getReason()).isEqualTo("Потрібне ТО");
    }

    @Test
    void listServiceDue_returnsAllDueDrones() {
        given(maintenanceService.findServiceDue()).willReturn(List.of(status));

        ServiceDueList reply = stub.listServiceDue(ServiceDueRequest.getDefaultInstance());

        assertThat(reply.getDronesList()).extracting(MaintenanceStatus::getDroneId).containsExactly(1L);
    }

    @Test
    void unexpectedFailure_returnsInternalStatus() {
        given(maintenanceService.getByDroneId(1L)).willThrow(new IllegalStateException("БД недоступна"));

        assertThatThrownBy(() -> stub.getStatus(DroneRequest.newBuilder().setDroneId(1L).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INTERNAL));
    }

    @Test
    void serverConfig_isDisabledByDefaultAndEnabledByProperty() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(GrpcServerConfig.class)
                .withBean(MaintenanceService.class, () -> maintenanceService);

        runner.run(context -> assertThat(context).doesNotHaveBean(GrpcServerLifecycle.class));
        runner.withPropertyValues("maintenance.grpc.server.enabled=true", "maintenance.grpc.server.port=0")
                .run(context -> {
                    assertThat(context).hasSingleBean(GrpcServerLifecycle.class);
                    assertThat(context.getBean(GrpcServerLifecycle.class).isRunning()).isTrue();
                });
    }
}
