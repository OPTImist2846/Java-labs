package com.example.fpvfleet.service;

import com.example.fpvfleet.dto.PilotFlightStatsDto;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.entity.PilotFlightStats;
import com.example.fpvfleet.repository.FlightLogRepository;
import com.example.fpvfleet.repository.PilotFlightStatsRepository;
import com.example.fpvfleet.repository.PilotFlightTotals;
import com.example.fpvfleet.repository.PilotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlightStatsService {

    private final PilotRepository pilotRepository;
    private final FlightLogRepository flightLogRepository;
    private final PilotFlightStatsRepository statsRepository;
    private final Clock clock;

    @Transactional
    public int recalculate(int periodDays) {
        if (periodDays < 1) {
            throw new IllegalArgumentException("periodDays має бути більшим за 0");
        }
        LocalDate windowEnd = LocalDate.now(clock);
        LocalDate windowStart = windowEnd.minusDays(periodDays);
        Map<Long, PilotFlightTotals> totals = flightLogRepository
                .sumByPilotBetween(windowStart.atStartOfDay(), windowEnd.atStartOfDay()).stream()
                .collect(Collectors.toMap(PilotFlightTotals::pilotId, Function.identity()));
        Map<Long, PilotFlightStats> existing = statsRepository.findAllByPeriodDays(periodDays).stream()
                .collect(Collectors.toMap(stats -> stats.getPilot().getId(), Function.identity()));

        int changed = 0;
        for (Pilot pilot : pilotRepository.findAll()) {
            PilotFlightTotals pilotTotals = totals.getOrDefault(pilot.getId(), new PilotFlightTotals(pilot.getId(), 0, 0));
            PilotFlightStats stats = existing.get(pilot.getId());
            if (stats == null) {
                stats = PilotFlightStats.builder().pilot(pilot).periodDays(periodDays).build();
            } else if (isUnchanged(stats, windowStart, windowEnd, pilotTotals)) {
                continue;
            }
            stats.setWindowStart(windowStart);
            stats.setWindowEnd(windowEnd);
            stats.setFlights((int) pilotTotals.flights());
            stats.setTotalMinutes(pilotTotals.totalMinutes());
            stats.setCalculatedAt(LocalDateTime.now(clock));
            statsRepository.save(stats);
            changed++;
        }
        log.info("Статистика польотів за {} днів: оновлено {} записів", periodDays, changed);
        return changed;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'PILOT')")
    public List<PilotFlightStatsDto> getAllStats() {
        return statsRepository.findAllWithPilots().stream()
                .map(stats -> new PilotFlightStatsDto(
                        stats.getPilot().getId(),
                        stats.getPilot().getUsername(),
                        stats.getPeriodDays(),
                        stats.getWindowStart(),
                        stats.getWindowEnd(),
                        stats.getFlights(),
                        stats.getTotalMinutes(),
                        stats.getCalculatedAt()))
                .toList();
    }

    private boolean isUnchanged(PilotFlightStats stats, LocalDate windowStart, LocalDate windowEnd,
                                PilotFlightTotals totals) {
        return Objects.equals(stats.getWindowStart(), windowStart)
                && Objects.equals(stats.getWindowEnd(), windowEnd)
                && stats.getFlights() == totals.flights()
                && stats.getTotalMinutes() == totals.totalMinutes();
    }
}
