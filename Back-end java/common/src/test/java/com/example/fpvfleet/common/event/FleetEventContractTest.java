package com.example.fpvfleet.common.event;

import com.example.fpvfleet.common.grpc.maintenance.DroneRequest;
import com.example.fpvfleet.common.grpc.maintenance.MaintenanceQueryGrpc;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FleetEventContractTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void droneRegisteredEvent_survivesJsonRoundTrip() {
        DroneRegisteredEvent event = new DroneRegisteredEvent(UUID.randomUUID(), Instant.parse("2026-11-26T18:00:00Z"),
                7L, "Nazgul", "5 inch", 3L);

        assertThat(mapper.readValue(mapper.writeValueAsString(event), DroneRegisteredEvent.class)).isEqualTo(event);
    }

    @Test
    void flightLoggedEvent_survivesJsonRoundTripWithoutDrone() {
        FlightLoggedEvent event = new FlightLoggedEvent(UUID.randomUUID(), Instant.parse("2026-11-26T18:00:00Z"),
                11L, null, 3L, 25, LocalDateTime.of(2026, 11, 26, 17, 30));

        FlightLoggedEvent restored = mapper.readValue(mapper.writeValueAsString(event), FlightLoggedEvent.class);

        assertThat(restored).isEqualTo(event);
        assertThat(restored.droneId()).isNull();
    }

    @Test
    void droneDecommissionedEvent_survivesJsonRoundTrip() {
        DroneDecommissionedEvent event = new DroneDecommissionedEvent(UUID.randomUUID(), Instant.now(), 7L);

        assertThat(mapper.readValue(mapper.writeValueAsString(event), DroneDecommissionedEvent.class)).isEqualTo(event);
    }

    @Test
    void routingKeys_areDistinctAndExchangeIsNamed() {
        assertThat(FleetEvents.EXCHANGE).isEqualTo("fleet.events");
        assertThat(java.util.Set.of(FleetEvents.DRONE_REGISTERED, FleetEvents.FLIGHT_LOGGED, FleetEvents.DRONE_DECOMMISSIONED))
                .hasSize(3);
    }

    @Test
    void grpcContract_isGeneratedFromProtoAtBuildTime() {
        assertThat(MaintenanceQueryGrpc.SERVICE_NAME).isEqualTo("fpvfleet.maintenance.v1.MaintenanceQuery");
        assertThat(DroneRequest.newBuilder().setDroneId(5L).build().getDroneId()).isEqualTo(5L);
    }
}
