package com.example.fpvmaintenance.messaging;

import com.example.fpvfleet.common.event.DroneDecommissionedEvent;
import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.common.event.FleetEvent;
import com.example.fpvfleet.common.event.FlightLoggedEvent;
import com.example.fpvmaintenance.entity.DroneMaintenance;
import com.example.fpvmaintenance.entity.MaintenanceState;
import com.example.fpvmaintenance.entity.ProcessedEvent;
import com.example.fpvmaintenance.repository.DroneMaintenanceRepository;
import com.example.fpvmaintenance.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class FleetEventHandler {

    static final String UNKNOWN_DRONE_NAME = "невідомий дрон";

    private final DroneMaintenanceRepository maintenanceRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final Clock clock;

    @Transactional
    public boolean handle(DroneRegisteredEvent event) {
        if (alreadyProcessed(event)) {
            return false;
        }
        DroneMaintenance record = findOrCreate(event.droneId());
        record.setDroneName(event.droneName());
        record.setPilotId(event.pilotId());
        maintenanceRepository.save(record);
        markProcessed(event);
        log.info("Подію {} оброблено: дрон {} '{}' зареєстровано в обслуговуванні",
                event.eventId(), event.droneId(), event.droneName());
        return true;
    }

    @Transactional
    public boolean handle(FlightLoggedEvent event) {
        if (alreadyProcessed(event)) {
            return false;
        }
        if (event.droneId() == null) {
            markProcessed(event);
            log.info("Подію {} оброблено: політ {} без дрона не впливає на обслуговування",
                    event.eventId(), event.flightLogId());
            return true;
        }
        DroneMaintenance record = findOrCreate(event.droneId());
        record.setTotalFlightMinutes(record.getTotalFlightMinutes() + event.durationMinutes());
        record.setMinutesSinceService(record.getMinutesSinceService() + event.durationMinutes());
        record.setFlightsSinceService(record.getFlightsSinceService() + 1);
        if (record.getPilotId() == null) {
            record.setPilotId(event.pilotId());
        }
        maintenanceRepository.save(record);
        markProcessed(event);
        log.info("Подію {} оброблено: дрону {} додано {} хв нальоту, з обслуговування {} хв",
                event.eventId(), event.droneId(), event.durationMinutes(), record.getMinutesSinceService());
        return true;
    }

    @Transactional
    public boolean handle(DroneDecommissionedEvent event) {
        if (alreadyProcessed(event)) {
            return false;
        }
        maintenanceRepository.findByDroneId(event.droneId()).ifPresent(record -> {
            record.setState(MaintenanceState.DECOMMISSIONED);
            maintenanceRepository.save(record);
        });
        markProcessed(event);
        log.info("Подію {} оброблено: дрон {} списано", event.eventId(), event.droneId());
        return true;
    }

    private boolean alreadyProcessed(FleetEvent event) {
        if (processedEventRepository.existsById(event.eventId().toString())) {
            log.info("Подію {} ({}) вже оброблено раніше, повтор пропущено",
                    event.eventId(), event.getClass().getSimpleName());
            return true;
        }
        return false;
    }

    private void markProcessed(FleetEvent event) {
        processedEventRepository.save(ProcessedEvent.of(
                event.eventId(), event.getClass().getSimpleName(), LocalDateTime.now(clock)));
    }

    private DroneMaintenance findOrCreate(Long droneId) {
        return maintenanceRepository.findByDroneId(droneId)
                .orElseGet(() -> DroneMaintenance.builder()
                        .droneId(droneId)
                        .droneName(UNKNOWN_DRONE_NAME)
                        .registeredAt(LocalDateTime.now(clock))
                        .build());
    }
}
