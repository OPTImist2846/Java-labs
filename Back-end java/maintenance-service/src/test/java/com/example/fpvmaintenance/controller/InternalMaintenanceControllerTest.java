package com.example.fpvmaintenance.controller;

import com.example.fpvmaintenance.dto.AirworthinessDto;
import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.service.MaintenanceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class InternalMaintenanceControllerTest {

    @Mock
    private MaintenanceService maintenanceService;

    @InjectMocks
    private InternalMaintenanceController controller;

    private final MaintenanceStatusDto status = new MaintenanceStatusDto(
            1L, "Nazgul", 1L, "ACTIVE", 100, 100, 2, 500, false, null, null);

    @Test
    void getStatus_returnsServiceResult() {
        given(maintenanceService.getByDroneId(1L)).willReturn(status);

        assertThat(controller.getStatus(1L).getBody()).isSameAs(status);
    }

    @Test
    void checkAirworthiness_returnsVerdict() {
        AirworthinessDto verdict = new AirworthinessDto(1L, true, "ok");
        given(maintenanceService.checkAirworthiness(1L)).willReturn(verdict);

        assertThat(controller.checkAirworthiness(1L).getBody()).isSameAs(verdict);
    }

    @Test
    void listServiceDue_returnsList() {
        given(maintenanceService.findServiceDue()).willReturn(List.of(status));

        assertThat(controller.listServiceDue().getBody()).containsExactly(status);
    }
}
