package com.example.fpvmaintenance.service;

import com.example.fpvmaintenance.config.MaintenanceProperties;
import com.example.fpvmaintenance.dto.AirworthinessDto;
import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.entity.DroneMaintenance;
import com.example.fpvmaintenance.entity.MaintenanceState;
import com.example.fpvmaintenance.exception.MaintenanceRecordNotFoundException;
import com.example.fpvmaintenance.repository.DroneMaintenanceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class MaintenanceServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private DroneMaintenanceRepository repository;

    @Test
    void getAll_mapsRecordsAndComputesServiceDue() {
        given(repository.findAllByOrderByDroneIdAsc()).willReturn(List.of(record(1L, 120L), record(2L, 650L)));

        List<MaintenanceStatusDto> result = service().getAll();

        assertThat(result).extracting(MaintenanceStatusDto::droneId).containsExactly(1L, 2L);
        assertThat(result.get(0).serviceDue()).isFalse();
        assertThat(result.get(0).minutesUntilService()).isEqualTo(480L);
        assertThat(result.get(1).serviceDue()).isTrue();
        assertThat(result.get(1).minutesUntilService()).isZero();
    }

    @Test
    void getByDroneId_unknownDrone_throwsNotFound() {
        given(repository.findByDroneId(9L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service().getByDroneId(9L))
                .isInstanceOf(MaintenanceRecordNotFoundException.class)
                .hasMessageContaining("9");
    }

    @Test
    void markServiced_resetsCountersAndStoresServiceTime() {
        DroneMaintenance record = record(1L, 700L);
        record.setFlightsSinceService(12);
        given(repository.findByDroneId(1L)).willReturn(Optional.of(record));

        MaintenanceStatusDto result = service().markServiced(1L);

        assertThat(result.minutesSinceService()).isZero();
        assertThat(result.flightsSinceService()).isZero();
        assertThat(result.serviceDue()).isFalse();
        assertThat(result.totalFlightMinutes()).isEqualTo(700L);
        assertThat(record.getLastServicedAt()).isEqualTo(LocalDateTime.of(2026, 11, 26, 10, 0));
    }

    @Test
    void markServiced_decommissionedDrone_throwsAndKeepsCounters() {
        DroneMaintenance record = record(1L, 700L);
        record.setState(MaintenanceState.DECOMMISSIONED);
        given(repository.findByDroneId(1L)).willReturn(Optional.of(record));

        assertThatThrownBy(() -> service().markServiced(1L)).isInstanceOf(IllegalStateException.class);
        assertThat(record.getMinutesSinceService()).isEqualTo(700L);
    }

    @Test
    void toDto_decommissionedDrone_isNeverServiceDue() {
        DroneMaintenance record = record(1L, 900L);
        record.setState(MaintenanceState.DECOMMISSIONED);

        assertThat(service().toDto(record).serviceDue()).isFalse();
    }

    @Test
    void maintenanceProperties_nonPositiveInterval_usesDefault() {
        assertThat(new MaintenanceProperties(0).serviceIntervalMinutes()).isEqualTo(600);
    }

    @Test
    void checkAirworthiness_activeDroneWithinInterval_isAirworthy() {
        given(repository.findByDroneId(1L)).willReturn(Optional.of(record(1L, 120L)));

        AirworthinessDto verdict = service().checkAirworthiness(1L);

        assertThat(verdict.airworthy()).isTrue();
        assertThat(verdict.reason()).contains("480");
    }

    @Test
    void checkAirworthiness_serviceDue_isNotAirworthy() {
        given(repository.findByDroneId(1L)).willReturn(Optional.of(record(1L, 650L)));

        AirworthinessDto verdict = service().checkAirworthiness(1L);

        assertThat(verdict.airworthy()).isFalse();
        assertThat(verdict.reason()).contains("обслуговування").contains("650");
    }

    @Test
    void checkAirworthiness_decommissioned_isNotAirworthy() {
        DroneMaintenance record = record(1L, 10L);
        record.setState(MaintenanceState.DECOMMISSIONED);
        given(repository.findByDroneId(1L)).willReturn(Optional.of(record));

        AirworthinessDto verdict = service().checkAirworthiness(1L);

        assertThat(verdict.airworthy()).isFalse();
        assertThat(verdict.reason()).isEqualTo("Дрон списано");
    }

    @Test
    void checkAirworthiness_unknownDrone_throwsNotFound() {
        given(repository.findByDroneId(9L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service().checkAirworthiness(9L)).isInstanceOf(MaintenanceRecordNotFoundException.class);
    }

    @Test
    void findServiceDue_returnsOnlyDronesOverInterval() {
        given(repository.findAllByOrderByDroneIdAsc()).willReturn(List.of(record(1L, 120L), record(2L, 650L)));

        assertThat(service().findServiceDue()).extracting(MaintenanceStatusDto::droneId).containsExactly(2L);
    }

    private MaintenanceService service() {
        return new MaintenanceService(repository, new MaintenanceProperties(600), CLOCK);
    }

    private DroneMaintenance record(Long droneId, long minutesSinceService) {
        return DroneMaintenance.builder()
                .id(droneId * 10)
                .droneId(droneId)
                .droneName("Drone " + droneId)
                .pilotId(1L)
                .totalFlightMinutes(minutesSinceService)
                .minutesSinceService(minutesSinceService)
                .flightsSinceService(3)
                .registeredAt(LocalDateTime.of(2026, 11, 1, 12, 0))
                .build();
    }
}
