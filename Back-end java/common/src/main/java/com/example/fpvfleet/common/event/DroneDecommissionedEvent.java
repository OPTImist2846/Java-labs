package com.example.fpvfleet.common.event;

import java.time.Instant;
import java.util.UUID;

public record DroneDecommissionedEvent(
        UUID eventId,
        Instant occurredAt,
        Long droneId) implements FleetEvent {
}
