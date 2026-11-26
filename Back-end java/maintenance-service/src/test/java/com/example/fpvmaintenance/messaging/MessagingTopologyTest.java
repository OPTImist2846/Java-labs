package com.example.fpvmaintenance.messaging;

import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.common.event.FlightLoggedEvent;
import com.example.fpvfleet.common.event.DroneDecommissionedEvent;
import com.example.fpvfleet.common.event.FleetEvents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class MessagingTopologyTest {

    @Mock
    private FleetEventHandler handler;

    @Test
    void queues_areDurableAndDeadLettered() {
        Declarables topology = new MessagingConfig().maintenanceTopology();

        assertThat(topology.getDeclarablesByType(Queue.class))
                .filteredOn(queue -> !queue.getName().equals(MessagingConfig.DEAD_LETTER_QUEUE))
                .hasSize(3)
                .allSatisfy(queue -> {
                    assertThat(queue.isDurable()).isTrue();
                    assertThat(queue.isAutoDelete()).isFalse();
                    assertThat(queue.getArguments()).containsEntry("x-dead-letter-exchange", MessagingConfig.DEAD_LETTER_EXCHANGE);
                });
    }

    @Test
    void queues_areBoundToFleetEventsByRoutingKey() {
        Declarables topology = new MessagingConfig().maintenanceTopology();

        assertThat(topology.getDeclarablesByType(Binding.class))
                .filteredOn(binding -> binding.getExchange().equals(FleetEvents.EXCHANGE))
                .extracting(Binding::getRoutingKey)
                .containsExactlyInAnyOrder(FleetEvents.DRONE_REGISTERED, FleetEvents.FLIGHT_LOGGED, FleetEvents.DRONE_DECOMMISSIONED);
    }

    @Test
    void listener_delegatesEachEventTypeToHandler() {
        FleetEventsListener listener = new FleetEventsListener(handler);
        DroneRegisteredEvent registered = new DroneRegisteredEvent(UUID.randomUUID(), Instant.now(), 1L, "N", "5", 1L);
        FlightLoggedEvent flight = new FlightLoggedEvent(UUID.randomUUID(), Instant.now(), 2L, 1L, 1L, 10, LocalDateTime.now());
        DroneDecommissionedEvent decommissioned = new DroneDecommissionedEvent(UUID.randomUUID(), Instant.now(), 1L);

        listener.onDroneRegistered(registered);
        listener.onFlightLogged(flight);
        listener.onDroneDecommissioned(decommissioned);

        then(handler).should().handle(registered);
        then(handler).should().handle(flight);
        then(handler).should().handle(decommissioned);
    }
}
