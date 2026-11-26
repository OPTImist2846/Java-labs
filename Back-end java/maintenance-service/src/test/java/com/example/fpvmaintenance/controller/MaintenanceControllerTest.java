package com.example.fpvmaintenance.controller;

import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.service.MaintenanceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class MaintenanceControllerTest {

    @Mock
    private MaintenanceService maintenanceService;

    @InjectMocks
    private MaintenanceController controller;

    private final MaintenanceStatusDto status = new MaintenanceStatusDto(
            1L, "Nazgul", 1L, "ACTIVE", 100, 100, 2, 500, false, null, null);

    @Test
    void getAll_returnsOk() {
        given(maintenanceService.getAll()).willReturn(List.of(status));

        ResponseEntity<List<MaintenanceStatusDto>> response = controller.getAll();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(status);
    }

    @Test
    void getByDroneId_returnsOk() {
        given(maintenanceService.getByDroneId(1L)).willReturn(status);

        assertThat(controller.getByDroneId(1L).getBody()).isSameAs(status);
    }

    @Test
    void markServiced_returnsUpdatedStatus() {
        given(maintenanceService.markServiced(1L)).willReturn(status);

        ResponseEntity<MaintenanceStatusDto> response = controller.markServiced(1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(status);
    }
}
