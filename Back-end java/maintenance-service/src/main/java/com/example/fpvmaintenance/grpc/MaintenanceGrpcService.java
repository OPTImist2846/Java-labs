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
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;

import java.util.function.Supplier;

@Slf4j
public class MaintenanceGrpcService extends MaintenanceQueryGrpc.MaintenanceQueryImplBase {

    private final MaintenanceService maintenanceService;

    public MaintenanceGrpcService(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @Override
    public void getStatus(DroneRequest request, StreamObserver<MaintenanceStatus> responseObserver) {
        respond(responseObserver, () -> toProto(maintenanceService.getByDroneId(request.getDroneId())));
    }

    @Override
    public void checkAirworthiness(DroneRequest request, StreamObserver<Airworthiness> responseObserver) {
        respond(responseObserver, () -> {
            AirworthinessDto verdict = maintenanceService.checkAirworthiness(request.getDroneId());
            return Airworthiness.newBuilder()
                    .setDroneId(verdict.droneId())
                    .setAirworthy(verdict.airworthy())
                    .setReason(verdict.reason())
                    .build();
        });
    }

    @Override
    public void listServiceDue(ServiceDueRequest request, StreamObserver<ServiceDueList> responseObserver) {
        respond(responseObserver, () -> ServiceDueList.newBuilder()
                .addAllDrones(maintenanceService.findServiceDue().stream().map(MaintenanceGrpcService::toProto).toList())
                .build());
    }

    private <T> void respond(StreamObserver<T> responseObserver, Supplier<T> call) {
        try {
            responseObserver.onNext(call.get());
            responseObserver.onCompleted();
        } catch (MaintenanceRecordNotFoundException e) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (RuntimeException e) {
            log.error("gRPC-виклик завершився помилкою", e);
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    static MaintenanceStatus toProto(MaintenanceStatusDto dto) {
        MaintenanceStatus.Builder builder = MaintenanceStatus.newBuilder()
                .setDroneId(dto.droneId())
                .setDroneName(dto.droneName())
                .setState(dto.state())
                .setTotalFlightMinutes(dto.totalFlightMinutes())
                .setMinutesSinceService(dto.minutesSinceService())
                .setFlightsSinceService(dto.flightsSinceService())
                .setMinutesUntilService(dto.minutesUntilService())
                .setServiceDue(dto.serviceDue());
        if (dto.lastServicedAt() != null) {
            builder.setLastServicedAt(dto.lastServicedAt().toString());
        }
        return builder.build();
    }
}
