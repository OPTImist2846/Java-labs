package com.example.fpvfleet.maintenance.grpc;

import com.example.fpvfleet.common.grpc.maintenance.Airworthiness;
import com.example.fpvfleet.common.grpc.maintenance.DroneRequest;
import com.example.fpvfleet.common.grpc.maintenance.MaintenanceQueryGrpc;
import com.example.fpvfleet.common.grpc.maintenance.MaintenanceStatus;
import com.example.fpvfleet.common.grpc.maintenance.ServiceDueRequest;
import com.example.fpvfleet.maintenance.AirworthinessVerdict;
import com.example.fpvfleet.maintenance.MaintenanceClient;
import com.example.fpvfleet.maintenance.MaintenanceDataNotFoundException;
import com.example.fpvfleet.maintenance.MaintenanceSummary;
import com.example.fpvfleet.maintenance.MaintenanceUnavailableException;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public class GrpcMaintenanceAdapter implements MaintenanceClient, AutoCloseable {

    private final ManagedChannel channel;
    private final MaintenanceQueryGrpc.MaintenanceQueryBlockingStub stub;
    private final Duration deadline;

    public GrpcMaintenanceAdapter(ManagedChannel channel, Duration deadline) {
        this.channel = channel;
        this.stub = MaintenanceQueryGrpc.newBlockingStub(channel);
        this.deadline = deadline;
    }

    @Override
    public MaintenanceSummary findStatus(Long droneId) {
        return call(droneId, client -> toSummary(client.getStatus(request(droneId))));
    }

    @Override
    public AirworthinessVerdict check(Long droneId) {
        return call(droneId, client -> {
            Airworthiness reply = client.checkAirworthiness(request(droneId));
            return new AirworthinessVerdict(reply.getDroneId(), reply.getAirworthy(), reply.getReason());
        });
    }

    @Override
    public List<MaintenanceSummary> findDueForService() {
        return call(null, client -> client.listServiceDue(ServiceDueRequest.getDefaultInstance())
                .getDronesList().stream()
                .map(GrpcMaintenanceAdapter::toSummary)
                .toList());
    }

    @Override
    public void close() {
        channel.shutdown();
        try {
            if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
                channel.shutdownNow();
            }
        } catch (InterruptedException e) {
            channel.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private <T> T call(Long droneId, Function<MaintenanceQueryGrpc.MaintenanceQueryBlockingStub, T> request) {
        try {
            return request.apply(stub.withDeadlineAfter(deadline.toMillis(), TimeUnit.MILLISECONDS));
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new MaintenanceDataNotFoundException(droneId);
            }
            throw new MaintenanceUnavailableException(
                    "Сервіс обслуговування недоступний по gRPC: " + e.getStatus().getCode(), e);
        }
    }

    private static DroneRequest request(Long droneId) {
        return DroneRequest.newBuilder().setDroneId(droneId).build();
    }

    static MaintenanceSummary toSummary(MaintenanceStatus status) {
        return new MaintenanceSummary(
                status.getDroneId(),
                status.getDroneName(),
                status.getState(),
                status.getTotalFlightMinutes(),
                status.getMinutesSinceService(),
                status.getFlightsSinceService(),
                status.getMinutesUntilService(),
                status.getServiceDue(),
                status.getLastServicedAt().isEmpty() ? null : status.getLastServicedAt());
    }
}
