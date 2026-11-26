package com.example.fpvmaintenance.service;

import com.example.fpvmaintenance.config.MaintenanceProperties;
import com.example.fpvmaintenance.dto.AirworthinessDto;
import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.entity.DroneMaintenance;
import com.example.fpvmaintenance.entity.MaintenanceState;
import com.example.fpvmaintenance.exception.MaintenanceRecordNotFoundException;
import com.example.fpvmaintenance.repository.DroneMaintenanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MaintenanceService {

    private final DroneMaintenanceRepository repository;
    private final MaintenanceProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<MaintenanceStatusDto> getAll() {
        return repository.findAllByOrderByDroneIdAsc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public MaintenanceStatusDto getByDroneId(Long droneId) {
        return toDto(find(droneId));
    }

    @Transactional(readOnly = true)
    public AirworthinessDto checkAirworthiness(Long droneId) {
        MaintenanceStatusDto status = toDto(find(droneId));
        if (MaintenanceState.DECOMMISSIONED.name().equals(status.state())) {
            return new AirworthinessDto(droneId, false, "Дрон списано");
        }
        if (status.serviceDue()) {
            return new AirworthinessDto(droneId, false,
                    "Потрібне технічне обслуговування: " + status.minutesSinceService() + " хв нальоту з моменту останнього ТО");
        }
        return new AirworthinessDto(droneId, true,
                "Придатний до польоту, до обслуговування " + status.minutesUntilService() + " хв");
    }

    @Transactional(readOnly = true)
    public List<MaintenanceStatusDto> findServiceDue() {
        return repository.findAllByOrderByDroneIdAsc().stream()
                .map(this::toDto)
                .filter(MaintenanceStatusDto::serviceDue)
                .toList();
    }

    @Transactional
    public MaintenanceStatusDto markServiced(Long droneId) {
        DroneMaintenance record = find(droneId);
        if (record.getState() == MaintenanceState.DECOMMISSIONED) {
            throw new IllegalStateException("Дрон " + droneId + " списаний, обслуговування неможливе");
        }
        record.setMinutesSinceService(0L);
        record.setFlightsSinceService(0);
        record.setLastServicedAt(LocalDateTime.now(clock));
        return toDto(record);
    }

    MaintenanceStatusDto toDto(DroneMaintenance record) {
        long interval = properties.serviceIntervalMinutes();
        long untilService = Math.max(0, interval - record.getMinutesSinceService());
        boolean active = record.getState() == MaintenanceState.ACTIVE;
        return new MaintenanceStatusDto(
                record.getDroneId(),
                record.getDroneName(),
                record.getPilotId(),
                record.getState().name(),
                record.getTotalFlightMinutes(),
                record.getMinutesSinceService(),
                record.getFlightsSinceService(),
                untilService,
                active && record.getMinutesSinceService() >= interval,
                record.getLastServicedAt(),
                record.getRegisteredAt());
    }

    private DroneMaintenance find(Long droneId) {
        return repository.findByDroneId(droneId)
                .orElseThrow(() -> new MaintenanceRecordNotFoundException(droneId));
    }
}
