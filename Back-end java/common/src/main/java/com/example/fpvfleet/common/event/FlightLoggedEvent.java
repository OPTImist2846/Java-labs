package com.example.fpvfleet.common.event;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record FlightLoggedEvent(
        UUID eventId,
        Instant occurredAt,
        Long flightLogId,
        Long droneId,
        Long pilotId,
        int durationMinutes,
        LocalDateTime flightDate) implements FleetEvent {
}
