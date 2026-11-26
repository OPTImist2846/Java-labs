package com.example.fpvmaintenance.messaging;

import com.example.fpvfleet.common.event.DroneDecommissionedEvent;
import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.common.event.FlightLoggedEvent;
import com.example.fpvmaintenance.entity.DroneMaintenance;
import com.example.fpvmaintenance.entity.MaintenanceState;
import com.example.fpvmaintenance.entity.ProcessedEvent;
import com.example.fpvmaintenance.repository.DroneMaintenanceRepository;
import com.example.fpvmaintenance.repository.ProcessedEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class FleetEventHandlerTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private DroneMaintenanceRepository maintenanceRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    private final Map<Long, DroneMaintenance> records = new HashMap<>();
    private final Set<String> processed = new HashSet<>();
    private FleetEventHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(maintenanceRepository.findByDroneId(anyLong()))
                .thenAnswer(invocation -> Optional.ofNullable(records.get(invocation.<Long>getArgument(0))));
        lenient().when(maintenanceRepository.save(any(DroneMaintenance.class))).thenAnswer(invocation -> {
            DroneMaintenance record = invocation.getArgument(0);
            records.put(record.getDroneId(), record);
            return record;
        });
        lenient().when(processedEventRepository.existsById(anyString()))
                .thenAnswer(invocation -> processed.contains(invocation.<String>getArgument(0)));
        lenient().when(processedEventRepository.save(any(ProcessedEvent.class))).thenAnswer(invocation -> {
            ProcessedEvent event = invocation.getArgument(0);
            processed.add(event.getEventId());
            return event;
        });
        handler = new FleetEventHandler(maintenanceRepository, processedEventRepository, CLOCK);
    }

    @Test
    void droneRegistered_createsMaintenanceRecord() {
        boolean applied = handler.handle(registered(UUID.randomUUID(), 7L, "Nazgul"));

        assertThat(applied).isTrue();
        assertThat(records.get(7L).getDroneName()).isEqualTo("Nazgul");
        assertThat(records.get(7L).getPilotId()).isEqualTo(1L);
        assertThat(records.get(7L).getState()).isEqualTo(MaintenanceState.ACTIVE);
        assertThat(records.get(7L).getRegisteredAt()).isEqualTo(LocalDateTime.of(2026, 11, 26, 10, 0));
    }

    @Test
    void flightLogged_sameEventDeliveredTwice_resultStaysTheSameAsAfterFirstProcessing() {
        handler.handle(registered(UUID.randomUUID(), 7L, "Nazgul"));
        FlightLoggedEvent flight = flight(UUID.randomUUID(), 7L, 25);

        boolean first = handler.handle(flight);
        long minutesAfterFirst = records.get(7L).getMinutesSinceService();
        int flightsAfterFirst = records.get(7L).getFlightsSinceService();
        boolean second = handler.handle(flight);

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(records.get(7L).getMinutesSinceService()).isEqualTo(minutesAfterFirst).isEqualTo(25L);
        assertThat(records.get(7L).getFlightsSinceService()).isEqualTo(flightsAfterFirst).isEqualTo(1);
        assertThat(records.get(7L).getTotalFlightMinutes()).isEqualTo(25L);
    }

    @Test
    void flightLogged_twoDifferentEvents_bothAreCounted() {
        handler.handle(registered(UUID.randomUUID(), 7L, "Nazgul"));

        handler.handle(flight(UUID.randomUUID(), 7L, 25));
        handler.handle(flight(UUID.randomUUID(), 7L, 15));

        assertThat(records.get(7L).getMinutesSinceService()).isEqualTo(40L);
        assertThat(records.get(7L).getFlightsSinceService()).isEqualTo(2);
    }

    @Test
    void flightLogged_beforeDroneRegistered_createsRecordThatRegistrationLaterCompletes() {
        handler.handle(flight(UUID.randomUUID(), 9L, 30));
        handler.handle(registered(UUID.randomUUID(), 9L, "Cinewhoop"));

        assertThat(records.get(9L).getDroneName()).isEqualTo("Cinewhoop");
        assertThat(records.get(9L).getMinutesSinceService()).isEqualTo(30L);
    }

    @Test
    void flightLogged_withoutDrone_isMarkedProcessedWithoutRecord() {
        boolean applied = handler.handle(flight(UUID.randomUUID(), null, 30));

        assertThat(applied).isTrue();
        assertThat(records).isEmpty();
        assertThat(processed).hasSize(1);
    }

    @Test
    void droneRegistered_redelivered_doesNotOverwriteLaterChanges() {
        DroneRegisteredEvent registration = registered(UUID.randomUUID(), 7L, "Nazgul");
        handler.handle(registration);
        handler.handle(flight(UUID.randomUUID(), 7L, 20));

        boolean applied = handler.handle(registration);

        assertThat(applied).isFalse();
        assertThat(records.get(7L).getMinutesSinceService()).isEqualTo(20L);
    }

    @Test
    void droneDecommissioned_marksRecordAndIsIdempotent() {
        handler.handle(registered(UUID.randomUUID(), 7L, "Nazgul"));
        DroneDecommissionedEvent decommissioned = new DroneDecommissionedEvent(UUID.randomUUID(), Instant.now(CLOCK), 7L);

        boolean first = handler.handle(decommissioned);
        boolean second = handler.handle(decommissioned);

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(records.get(7L).getState()).isEqualTo(MaintenanceState.DECOMMISSIONED);
    }

    @Test
    void droneDecommissioned_unknownDrone_isOnlyMarkedProcessed() {
        given(maintenanceRepository.findByDroneId(42L)).willReturn(Optional.empty());

        boolean applied = handler.handle(new DroneDecommissionedEvent(UUID.randomUUID(), Instant.now(CLOCK), 42L));

        assertThat(applied).isTrue();
        assertThat(records).isEmpty();
    }

    private DroneRegisteredEvent registered(UUID id, Long droneId, String name) {
        return new DroneRegisteredEvent(id, Instant.now(CLOCK), droneId, name, "5 inch", 1L);
    }

    private FlightLoggedEvent flight(UUID id, Long droneId, int minutes) {
        return new FlightLoggedEvent(id, Instant.now(CLOCK), 100L, droneId, 1L, minutes,
                LocalDateTime.of(2026, 11, 25, 18, 0));
    }
}
