package com.example.fpvmaintenance.messaging;

import com.example.fpvfleet.common.event.DroneDecommissionedEvent;
import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.common.event.FlightLoggedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FleetEventsListener {

    private final FleetEventHandler handler;

    @RabbitListener(queues = MessagingConfig.DRONE_REGISTERED_QUEUE)
    public void onDroneRegistered(DroneRegisteredEvent event) {
        handler.handle(event);
    }

    @RabbitListener(queues = MessagingConfig.FLIGHT_LOGGED_QUEUE)
    public void onFlightLogged(FlightLoggedEvent event) {
        handler.handle(event);
    }

    @RabbitListener(queues = MessagingConfig.DRONE_DECOMMISSIONED_QUEUE)
    public void onDroneDecommissioned(DroneDecommissionedEvent event) {
        handler.handle(event);
    }
}
