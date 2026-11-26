package com.example.fpvfleet.service;

import com.example.fpvfleet.aop.AuditAction;
import com.example.fpvfleet.common.event.DroneDecommissionedEvent;
import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.aop.Audited;
import com.example.fpvfleet.dto.DroneDto;
import com.example.fpvfleet.entity.Drone;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.mapper.DroneMapper;
import com.example.fpvfleet.repository.DroneRepository;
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
public class DroneService {

    private final DroneRepository droneRepository;
    private final PilotRepository pilotRepository;
    private final DroneMapper droneMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public List<DroneDto> getAllDrones() {
        return droneRepository.findAll().stream()
                .map(droneMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public DroneDto getDroneById(Long id) {
        return droneMapper.toDto(findDrone(id));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public List<DroneDto> getDronesByPilotId(Long pilotId) {
        return droneRepository.findAllByPilotId(pilotId).stream()
                .map(droneMapper::toDto)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    @Audited(action = AuditAction.CREATE, resource = "Drone")
    public DroneDto createDrone(DroneDto droneDto) {
        Drone drone = droneMapper.toEntity(droneDto);
        drone.setId(null);
        drone.setPilot(findPilot(droneDto.getPilotId()));
        Drone saved = droneRepository.save(drone);
        eventPublisher.publishEvent(new DroneRegisteredEvent(UUID.randomUUID(), Instant.now(),
                saved.getId(), saved.getName(), saved.getFrameSize(), saved.getPilot().getId()));
        return droneMapper.toDto(saved);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    @Audited(action = AuditAction.UPDATE, resource = "Drone")
    public DroneDto updateDrone(Long id, DroneDto droneDto) {
        Drone drone = findDrone(id);
        droneMapper.updateEntity(droneDto, drone);
        drone.setPilot(findPilot(droneDto.getPilotId()));
        return droneMapper.toDto(drone);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    @Audited(action = AuditAction.DELETE, resource = "Drone")
    public void deleteDrone(Long id) {
        droneRepository.delete(findDrone(id));
        eventPublisher.publishEvent(new DroneDecommissionedEvent(UUID.randomUUID(), Instant.now(), id));
    }

    private Drone findDrone(Long id) {
        return droneRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Дрон з ID " + id + " не знайдено"));
    }

    private Pilot findPilot(Long pilotId) {
        if (pilotId == null) {
            throw new IllegalArgumentException("pilotId є обов'язковим");
        }
        return pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResourceNotFoundException("Пілота з ID " + pilotId + " не знайдено"));
    }
}
