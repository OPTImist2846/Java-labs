package com.example.fpvfleet.maintenance;

import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.repository.DroneRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DroneMaintenanceService {

    private final DroneRepository droneRepository;
    private final MaintenanceStatusLookup statusLookup;
    private final ServiceDueLookup serviceDueLookup;

    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public MaintenanceSummary getMaintenance(Long droneId) {
        if (!droneRepository.existsById(droneId)) {
            throw new ResourceNotFoundException("Дрон з ID " + droneId + " не знайдено");
        }
        return statusLookup.findStatus(droneId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public List<MaintenanceSummary> getDronesDueForService() {
        return serviceDueLookup.findDueForService();
    }
}
