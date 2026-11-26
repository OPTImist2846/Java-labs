package com.example.fpvfleet.common.event;

import java.time.Instant;
import java.util.UUID;

public record DroneRegisteredEvent(
        UUID eventId,
        Instant occurredAt,
        Long droneId,
        String droneName,
        String frameSize,
        Long pilotId) implements FleetEvent {
}
