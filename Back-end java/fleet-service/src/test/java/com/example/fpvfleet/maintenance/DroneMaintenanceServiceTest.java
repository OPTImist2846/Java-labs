package com.example.fpvfleet.maintenance;

import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.repository.DroneRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class DroneMaintenanceServiceTest {

    @Mock
    private DroneRepository droneRepository;

    @Mock
    private MaintenanceStatusLookup statusLookup;

    @Mock
    private ServiceDueLookup serviceDueLookup;

    private final MaintenanceSummary summary =
            new MaintenanceSummary(1L, "Nazgul", "ACTIVE", 100, 100, 3, 500, false, null);

    @Test
    void getMaintenance_existingDrone_returnsLookupResult() {
        given(droneRepository.existsById(1L)).willReturn(true);
        given(statusLookup.findStatus(1L)).willReturn(summary);

        assertThat(service().getMaintenance(1L)).isSameAs(summary);
    }

    @Test
    void getMaintenance_unknownDrone_throwsWithoutRemoteCall() {
        given(droneRepository.existsById(9L)).willReturn(false);

        assertThatThrownBy(() -> service().getMaintenance(9L)).isInstanceOf(ResourceNotFoundException.class);
        then(statusLookup).should(never()).findStatus(any());
    }

    @Test
    void getDronesDueForService_returnsLookupResult() {
        given(serviceDueLookup.findDueForService()).willReturn(List.of(summary));

        assertThat(service().getDronesDueForService()).containsExactly(summary);
    }

    @Test
    void controller_delegatesToService() {
        DroneMaintenanceService service = org.mockito.Mockito.mock(DroneMaintenanceService.class);
        given(service.getMaintenance(1L)).willReturn(summary);
        given(service.getDronesDueForService()).willReturn(List.of(summary));
        DroneMaintenanceController controller = new DroneMaintenanceController(service);

        assertThat(controller.getMaintenance(1L).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(controller.getMaintenance(1L).getBody()).isSameAs(summary);
        assertThat(controller.getDronesDueForService().getBody()).containsExactly(summary);
    }

    private DroneMaintenanceService service() {
        return new DroneMaintenanceService(droneRepository, statusLookup, serviceDueLookup);
    }
}
