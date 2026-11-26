package com.example.fpvfleet.messaging;

import com.example.fpvfleet.common.event.DroneDecommissionedEvent;
import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.common.event.FleetEvents;
import com.example.fpvfleet.common.event.FlightLoggedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class FleetEventRelayTest {

    @Mock
    private AmqpTemplate amqpTemplate;

    @Test
    void onDroneRegistered_sendsToFleetExchangeWithRoutingKey() {
        DroneRegisteredEvent event = new DroneRegisteredEvent(UUID.randomUUID(), Instant.now(), 1L, "Nazgul", "5 inch", 2L);

        new FleetEventRelay(amqpTemplate).onDroneRegistered(event);

        then(amqpTemplate).should().convertAndSend(FleetEvents.EXCHANGE, FleetEvents.DRONE_REGISTERED, event);
    }

    @Test
    void onFlightLogged_sendsToFleetExchangeWithRoutingKey() {
        FlightLoggedEvent event = new FlightLoggedEvent(UUID.randomUUID(), Instant.now(), 5L, 1L, 2L, 30, LocalDateTime.now());

        new FleetEventRelay(amqpTemplate).onFlightLogged(event);

        then(amqpTemplate).should().convertAndSend(FleetEvents.EXCHANGE, FleetEvents.FLIGHT_LOGGED, event);
    }

    @Test
    void onDroneDecommissioned_sendsToFleetExchangeWithRoutingKey() {
        DroneDecommissionedEvent event = new DroneDecommissionedEvent(UUID.randomUUID(), Instant.now(), 1L);

        new FleetEventRelay(amqpTemplate).onDroneDecommissioned(event);

        then(amqpTemplate).should().convertAndSend(FleetEvents.EXCHANGE, FleetEvents.DRONE_DECOMMISSIONED, event);
    }

    @Test
    void everyRelayMethod_runsOnlyAfterCommit() {
        Method[] listeners = Arrays.stream(FleetEventRelay.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(TransactionalEventListener.class))
                .toArray(Method[]::new);

        assertThat(listeners).hasSize(3);
        assertThat(listeners).allSatisfy(method -> assertThat(
                method.getAnnotation(TransactionalEventListener.class).phase()).isEqualTo(TransactionPhase.AFTER_COMMIT));
    }

    @Test
    void messagingConfig_declaresDurableTopicExchangeAndJsonConverter() {
        MessagingConfig config = new MessagingConfig();

        assertThat(config.fleetEventsExchange().getName()).isEqualTo(FleetEvents.EXCHANGE);
        assertThat(config.fleetEventsExchange().isDurable()).isTrue();
        assertThat(config.messageConverter()).isNotNull();
    }
}
