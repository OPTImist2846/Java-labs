package com.example.fpvfleet.maintenance;

import com.example.fpvfleet.common.grpc.maintenance.Airworthiness;
import com.example.fpvfleet.common.grpc.maintenance.DroneRequest;
import com.example.fpvfleet.common.grpc.maintenance.MaintenanceQueryGrpc;
import com.example.fpvfleet.common.grpc.maintenance.MaintenanceStatus;
import com.example.fpvfleet.common.grpc.maintenance.ServiceDueList;
import com.example.fpvfleet.common.grpc.maintenance.ServiceDueRequest;
import com.example.fpvfleet.maintenance.grpc.GrpcMaintenanceAdapter;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GrpcMaintenanceAdapterTest {

    private static final Duration DEADLINE = Duration.ofMillis(300);

    private Server server;
    private GrpcMaintenanceAdapter client;

    @BeforeEach
    void start() throws IOException {
        String name = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(name).directExecutor().addService(new FakeMaintenance()).build().start();
        client = new GrpcMaintenanceAdapter(InProcessChannelBuilder.forName(name).build(), DEADLINE);
    }

    @AfterEach
    void stop() {
        client.close();
        server.shutdownNow();
    }

    @Test
    void findStatus_ok_mapsReply() {
        MaintenanceSummary summary = client.findStatus(1L);

        assertThat(summary.droneId()).isEqualTo(1L);
        assertThat(summary.droneName()).isEqualTo("Nazgul");
        assertThat(summary.minutesSinceService()).isEqualTo(90L);
        assertThat(summary.lastServicedAt()).isNull();
    }

    @Test
    void check_ok_mapsVerdict() {
        AirworthinessVerdict verdict = client.check(1L);

        assertThat(verdict.airworthy()).isFalse();
        assertThat(verdict.reason()).isEqualTo("Потрібне ТО");
    }

    @Test
    void findDueForService_ok_mapsList() {
        List<MaintenanceSummary> due = client.findDueForService();

        assertThat(due).extracting(MaintenanceSummary::droneId).containsExactly(1L);
    }

    @Test
    void findStatus_notFoundStatus_isTranslatedToNotFound() {
        assertThatThrownBy(() -> client.findStatus(404L))
                .isInstanceOf(MaintenanceDataNotFoundException.class)
                .hasMessageContaining("404");
    }

    @Test
    void findStatus_unavailableStatus_isTranslatedToUnavailable() {
        assertThatThrownBy(() -> client.findStatus(503L))
                .isInstanceOf(MaintenanceUnavailableException.class)
                .hasCauseInstanceOf(StatusRuntimeException.class);
    }

    @Test
    void findStatus_otherErrorStatus_isTranslatedToUnavailable() {
        assertThatThrownBy(() -> client.findStatus(500L))
                .isInstanceOf(MaintenanceUnavailableException.class)
                .hasMessageContaining("INTERNAL");
    }

    @Test
    void findStatus_slowerThanDeadline_isTranslatedToUnavailable() {
        assertThatThrownBy(() -> client.findStatus(777L))
                .isInstanceOf(MaintenanceUnavailableException.class)
                .hasMessageContaining("DEADLINE_EXCEEDED");
    }

    private static final class FakeMaintenance extends MaintenanceQueryGrpc.MaintenanceQueryImplBase {

        @Override
        public void getStatus(DroneRequest request, StreamObserver<MaintenanceStatus> observer) {
            long id = request.getDroneId();
            if (id == 404L) {
                observer.onError(Status.NOT_FOUND.withDescription("немає").asRuntimeException());
                return;
            }
            if (id == 503L) {
                observer.onError(Status.UNAVAILABLE.asRuntimeException());
                return;
            }
            if (id == 500L) {
                observer.onError(Status.INTERNAL.withDescription("збій").asRuntimeException());
                return;
            }
            if (id == 777L) {
                try {
                    Thread.sleep(DEADLINE.multipliedBy(3).toMillis());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            observer.onNext(status(id));
            observer.onCompleted();
        }

        @Override
        public void checkAirworthiness(DroneRequest request, StreamObserver<Airworthiness> observer) {
            observer.onNext(Airworthiness.newBuilder()
                    .setDroneId(request.getDroneId()).setAirworthy(false).setReason("Потрібне ТО").build());
            observer.onCompleted();
        }

        @Override
        public void listServiceDue(ServiceDueRequest request, StreamObserver<ServiceDueList> observer) {
            observer.onNext(ServiceDueList.newBuilder().addDrones(status(1L)).build());
            observer.onCompleted();
        }

        private static MaintenanceStatus status(long id) {
            return MaintenanceStatus.newBuilder()
                    .setDroneId(id).setDroneName("Nazgul").setState("ACTIVE")
                    .setTotalFlightMinutes(120).setMinutesSinceService(90).setFlightsSinceService(4)
                    .setMinutesUntilService(510).setServiceDue(false)
                    .build();
        }
    }
}
