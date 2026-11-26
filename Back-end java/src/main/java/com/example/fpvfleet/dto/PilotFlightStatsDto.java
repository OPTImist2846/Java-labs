package com.example.fpvfleet.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record PilotFlightStatsDto(
        Long pilotId,
        String username,
        Integer periodDays,
        LocalDate windowStart,
        LocalDate windowEnd,
        Integer flights,
        Long totalMinutes,
        LocalDateTime calculatedAt) {
}
