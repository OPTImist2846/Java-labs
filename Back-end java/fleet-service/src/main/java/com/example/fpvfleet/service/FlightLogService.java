package com.example.fpvfleet.service;

import com.example.fpvfleet.aop.AuditAction;
import com.example.fpvfleet.aop.Audited;
import com.example.fpvfleet.aop.RateLimited;
import com.example.fpvfleet.common.event.FlightLoggedEvent;
import com.example.fpvfleet.dto.FlightLogDto;
import com.example.fpvfleet.entity.Drone;
import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.maintenance.AirworthinessCheck;
import com.example.fpvfleet.maintenance.AirworthinessVerdict;
import com.example.fpvfleet.maintenance.DroneNotAirworthyException;
import com.example.fpvfleet.maintenance.MaintenanceDataNotFoundException;
import com.example.fpvfleet.mapper.FlightLogMapper;
import com.example.fpvfleet.repository.DroneRepository;
import com.example.fpvfleet.repository.FlightLogRepository;
import com.example.fpvfleet.repository.PilotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FlightLogService {

    private final FlightLogRepository flightLogRepository;
    private final PilotRepository pilotRepository;
    private final DroneRepository droneRepository;
    private final FlightLogMapper flightLogMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final AirworthinessCheck airworthinessCheck;

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public List<FlightLogDto> getAllLogs() {
        return flightLogRepository.findAll().stream()
                .map(flightLogMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public FlightLogDto getLogById(Long id) {
        return flightLogMapper.toDto(findLog(id));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    @Audited(action = AuditAction.CREATE, resource = "FlightLog")
    @RateLimited(maxCalls = 5, windowSeconds = 60)
    public FlightLogDto createLog(FlightLogDto flightLogDto) {
        validate(flightLogDto);
        FlightLog log = flightLogMapper.toEntity(flightLogDto);
        log.setId(null);
        log.setPilot(findPilot(flightLogDto.getPilotId()));
        log.setDrone(findDrone(flightLogDto.getDroneId()));
        ensureAirworthy(log.getDrone());
        FlightLog saved = flightLogRepository.save(log);
        eventPublisher.publishEvent(new FlightLoggedEvent(UUID.randomUUID(), Instant.now(), saved.getId(),
                saved.getDrone() == null ? null : saved.getDrone().getId(), saved.getPilot().getId(),
                saved.getDurationMinutes(), saved.getFlightDate()));
        return flightLogMapper.toDto(saved);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public List<FlightLogDto> createLogs(List<FlightLogDto> flightLogDtos) {
        if (flightLogDtos == null || flightLogDtos.isEmpty()) {
            throw new IllegalArgumentException("Пакет журналів польотів порожній");
        }
        return flightLogDtos.stream()
                .map(this::createLog)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    @Audited(action = AuditAction.UPDATE, resource = "FlightLog")
    public FlightLogDto updateLog(Long id, FlightLogDto flightLogDto) {
        FlightLog log = findLog(id);
        validate(flightLogDto);
        flightLogMapper.updateEntity(flightLogDto, log);
        log.setPilot(findPilot(flightLogDto.getPilotId()));
        log.setDrone(findDrone(flightLogDto.getDroneId()));
        return flightLogMapper.toDto(log);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    @Audited(action = AuditAction.DELETE, resource = "FlightLog")
    public void deleteLog(Long id) {
        flightLogRepository.delete(findLog(id));
    }

    private void validate(FlightLogDto flightLogDto) {
        if (flightLogDto.getDurationMinutes() == null || flightLogDto.getDurationMinutes() <= 0) {
            throw new IllegalArgumentException("Тривалість польоту має бути більшою за 0 хвилин");
        }
        if (flightLogDto.getEnvironment() == null || flightLogDto.getEnvironment().isBlank()) {
            throw new IllegalArgumentException("Середовище польоту є обов'язковим");
        }
        if (flightLogDto.getFlightDate() == null) {
            throw new IllegalArgumentException("Дата польоту є обов'язковою");
        }
    }

    private void ensureAirworthy(Drone drone) {
        if (drone == null) {
            return;
        }
        AirworthinessVerdict verdict;
        try {
            verdict = airworthinessCheck.check(drone.getId());
        } catch (MaintenanceDataNotFoundException e) {
            return;
        }
        if (!verdict.airworthy()) {
            throw new DroneNotAirworthyException(drone.getId(), verdict.reason());
        }
    }

    private FlightLog findLog(Long id) {
        return flightLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Журнал польоту з ID " + id + " не знайдено"));
    }

    private Pilot findPilot(Long pilotId) {
        if (pilotId == null) {
            throw new IllegalArgumentException("pilotId є обов'язковим");
        }
        return pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResourceNotFoundException("Пілота з ID " + pilotId + " не знайдено"));
    }

    private Drone findDrone(Long droneId) {
        if (droneId == null) {
            return null;
        }
        return droneRepository.findById(droneId)
                .orElseThrow(() -> new ResourceNotFoundException("Дрона з ID " + droneId + " не знайдено"));
    }
}
