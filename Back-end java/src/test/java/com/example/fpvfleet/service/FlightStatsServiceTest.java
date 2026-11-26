package com.example.fpvfleet.service;

import com.example.fpvfleet.dto.PilotFlightStatsDto;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.entity.PilotFlightStats;
import com.example.fpvfleet.repository.FlightLogRepository;
import com.example.fpvfleet.repository.PilotFlightStatsRepository;
import com.example.fpvfleet.repository.PilotFlightTotals;
import com.example.fpvfleet.repository.PilotRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class FlightStatsServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 26);

    @Mock
    private PilotRepository pilotRepository;

    @Mock
    private FlightLogRepository flightLogRepository;

    @Mock
    private PilotFlightStatsRepository statsRepository;

    @Captor
    private ArgumentCaptor<PilotFlightStats> statsCaptor;

    @Test
    void recalculate_newPilots_createsStatsIncludingPilotsWithoutFlights() {
        Pilot active = pilot(1L, "ace");
        Pilot idle = pilot(2L, "rookie");
        given(pilotRepository.findAll()).willReturn(List.of(active, idle));
        given(flightLogRepository.sumByPilotBetween(TODAY.minusDays(30).atStartOfDay(), TODAY.atStartOfDay()))
                .willReturn(List.of(new PilotFlightTotals(1L, 3, 45)));
        given(statsRepository.findAllByPeriodDays(30)).willReturn(List.of());

        int changed = service().recalculate(30);

        assertThat(changed).isEqualTo(2);
        then(statsRepository).should(org.mockito.Mockito.times(2)).save(statsCaptor.capture());
        PilotFlightStats aceStats = statsCaptor.getAllValues().get(0);
        assertThat(aceStats.getPilot()).isSameAs(active);
        assertThat(aceStats.getFlights()).isEqualTo(3);
        assertThat(aceStats.getTotalMinutes()).isEqualTo(45L);
        assertThat(aceStats.getWindowStart()).isEqualTo(TODAY.minusDays(30));
        assertThat(aceStats.getWindowEnd()).isEqualTo(TODAY);
        assertThat(statsCaptor.getAllValues().get(1).getFlights()).isZero();
    }

    @Test
    void recalculate_statsAlreadyUpToDate_changesNothing() {
        Pilot ace = pilot(1L, "ace");
        given(pilotRepository.findAll()).willReturn(List.of(ace));
        given(flightLogRepository.sumByPilotBetween(any(), any())).willReturn(List.of(new PilotFlightTotals(1L, 3, 45)));
        given(statsRepository.findAllByPeriodDays(30)).willReturn(List.of(stats(ace, 3, 45L)));

        int changed = service().recalculate(30);

        assertThat(changed).isZero();
        then(statsRepository).should(never()).save(any());
    }

    @Test
    void recalculate_newFlightSinceLastRun_updatesExistingRow() {
        Pilot ace = pilot(1L, "ace");
        PilotFlightStats existing = stats(ace, 3, 45L);
        given(pilotRepository.findAll()).willReturn(List.of(ace));
        given(flightLogRepository.sumByPilotBetween(any(), any())).willReturn(List.of(new PilotFlightTotals(1L, 4, 60)));
        given(statsRepository.findAllByPeriodDays(30)).willReturn(List.of(existing));

        int changed = service().recalculate(30);

        assertThat(changed).isEqualTo(1);
        then(statsRepository).should().save(existing);
        assertThat(existing.getFlights()).isEqualTo(4);
        assertThat(existing.getTotalMinutes()).isEqualTo(60L);
    }

    @Test
    void recalculate_nonPositivePeriod_throws() {
        assertThatThrownBy(() -> service().recalculate(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("periodDays");
        then(statsRepository).should(never()).save(any());
    }

    @Test
    void getAllStats_mapsEntitiesToDtos() {
        given(statsRepository.findAllWithPilots()).willReturn(List.of(stats(pilot(1L, "ace"), 2, 30L)));

        List<PilotFlightStatsDto> result = service().getAllStats();

        assertThat(result).singleElement().satisfies(dto -> {
            assertThat(dto.pilotId()).isEqualTo(1L);
            assertThat(dto.username()).isEqualTo("ace");
            assertThat(dto.flights()).isEqualTo(2);
            assertThat(dto.totalMinutes()).isEqualTo(30L);
            assertThat(dto.periodDays()).isEqualTo(30);
        });
    }

    private FlightStatsService service() {
        return new FlightStatsService(pilotRepository, flightLogRepository, statsRepository, CLOCK);
    }

    private Pilot pilot(Long id, String username) {
        return Pilot.builder().id(id).username(username).email(username + "@fpv.local").role("PILOT").build();
    }

    private PilotFlightStats stats(Pilot pilot, int flights, long minutes) {
        return PilotFlightStats.builder()
                .id(pilot.getId() * 10)
                .pilot(pilot)
                .periodDays(30)
                .windowStart(TODAY.minusDays(30))
                .windowEnd(TODAY)
                .flights(flights)
                .totalMinutes(minutes)
                .calculatedAt(LocalDateTime.of(2026, 11, 26, 9, 0))
                .build();
    }
}
