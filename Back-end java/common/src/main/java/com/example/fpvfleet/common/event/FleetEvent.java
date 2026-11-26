package com.example.fpvfleet.common.event;

import java.time.Instant;
import java.util.UUID;

public interface FleetEvent {

    UUID eventId();

    Instant occurredAt();
}
