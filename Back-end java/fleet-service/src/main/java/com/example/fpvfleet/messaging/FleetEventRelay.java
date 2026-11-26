package com.example.fpvfleet.messaging;

import com.example.fpvfleet.common.event.DroneDecommissionedEvent;
import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.common.event.FleetEvent;
import com.example.fpvfleet.common.event.FleetEvents;
import com.example.fpvfleet.common.event.FlightLoggedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class FleetEventRelay {

    private final AmqpTemplate amqpTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDroneRegistered(DroneRegisteredEvent event) {
        send(FleetEvents.DRONE_REGISTERED, event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFlightLogged(FlightLoggedEvent event) {
        send(FleetEvents.FLIGHT_LOGGED, event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDroneDecommissioned(DroneDecommissionedEvent event) {
        send(FleetEvents.DRONE_DECOMMISSIONED, event);
    }

    private void send(String routingKey, FleetEvent event) {
        amqpTemplate.convertAndSend(FleetEvents.EXCHANGE, routingKey, event);
        log.info("Опубліковано подію {} {} після коміту транзакції", routingKey, event.eventId());
    }
}
